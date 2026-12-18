package br.com.controlemedicamentos.aviso;

import br.com.controlemedicamentos.Cenario;
import br.com.controlemedicamentos.EnviadorFalso;
import br.com.controlemedicamentos.IntegracaoTest;
import br.com.controlemedicamentos.RelogioDeTeste;
import br.com.controlemedicamentos.dose.Dose;
import br.com.controlemedicamentos.dose.DoseRepository;
import br.com.controlemedicamentos.dose.StatusDose;
import br.com.controlemedicamentos.notificacao.DespachoNotificacoes;
import br.com.controlemedicamentos.paciente.Paciente;
import br.com.controlemedicamentos.paciente.PapelVinculo;
import br.com.controlemedicamentos.posologia.Posologia;
import br.com.controlemedicamentos.usuario.Usuario;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import static br.com.controlemedicamentos.Cenario.sp;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Família de teste:
 * <ul>
 *   <li>Felipe: responsável (registra doses e recebe alertas)</li>
 *   <li>Carlos: cuidador contratado (registra doses, NÃO recebe alertas)</li>
 *   <li>Ana: filha que mora longe (NÃO registra doses, recebe alertas)</li>
 * </ul>
 * Dona Maria toma Losartana às 08:00, com tolerância de 30 min.
 */
@IntegracaoTest
@Transactional
class AvisosDoseIT {

    @Autowired Cenario cenario;
    @Autowired AvisosDoseService avisos;
    @Autowired DespachoNotificacoes despacho;
    @Autowired DoseRepository doses;
    @Autowired EnviadorFalso carteiro;
    @Autowired RelogioDeTeste relogio;

    Usuario felipe;
    Dose dose;

    @BeforeEach
    void setUp() {
        carteiro.limpar();
        felipe = cenario.usuario("Felipe", "felipe@exemplo.com");
        Usuario carlos = cenario.usuario("Carlos", "carlos@exemplo.com");
        Usuario ana = cenario.usuario("Ana", "ana@exemplo.com");
        Paciente maria = cenario.paciente("Dona Maria", felipe);
        cenario.vinculo(carlos, maria, PapelVinculo.CUIDADOR, true, false);
        cenario.vinculo(ana, maria, PapelVinculo.FAMILIAR, false, true);
        Posologia p = cenario.horarios(cenario.medicamento(maria, "Losartana 50mg"),
                LocalDate.of(2026, 11, 1), LocalTime.of(8, 0));
        dose = doses.save(new Dose(p, sp(2026, 11, 11, 8, 0)));
    }

    @AfterEach
    void tearDown() {
        relogio.voltarAoNormal();
        carteiro.limpar();
    }

    // ---- lembretes ------------------------------------------------------------------

    @Test
    void noHorarioLembraQuemCuidaDasDoses() {
        relogio.definir(sp(2026, 11, 11, 8, 0));

        avisos.enviarLembretes();
        enviarTudo();

        assertThat(carteiro.enviados()).extracting(EnviadorFalso.Enviado::para)
                .containsExactlyInAnyOrder("felipe@exemplo.com", "carlos@exemplo.com"); // Ana não registra doses
    }

    @Test
    void lembreteNaoSeRepeteNosMinutosSeguintes() {
        relogio.definir(sp(2026, 11, 11, 8, 0));
        assertThat(avisos.enviarLembretes()).isEqualTo(2);

        relogio.definir(sp(2026, 11, 11, 8, 1));
        assertThat(avisos.enviarLembretes()).isZero();
    }

    @Test
    void naoLembraAntesDaHoraNemMuitoDepois() {
        relogio.definir(sp(2026, 11, 11, 7, 59));
        assertThat(avisos.enviarLembretes()).isZero();

        relogio.definir(sp(2026, 11, 11, 8, 11)); // passou a janela de 10 min
        assertThat(avisos.enviarLembretes()).isZero();
    }

    @Test
    void jobAtrasadoAindaLembraDentroDaJanela() {
        relogio.definir(sp(2026, 11, 11, 8, 7));
        assertThat(avisos.enviarLembretes()).isEqualTo(2);
    }

    @Test
    void naoLembraDoseQueJaFoiTomada() {
        dose.marcarTomada(felipe, sp(2026, 11, 11, 7, 55), sp(2026, 11, 11, 7, 56));
        relogio.definir(sp(2026, 11, 11, 8, 0));

        assertThat(avisos.enviarLembretes()).isZero();
    }

    // ---- dose perdida ----------------------------------------------------------------

    @Test
    void dentroDaToleranciaAindaNaoEhPerdida() {
        relogio.definir(sp(2026, 11, 11, 8, 30));

        assertThat(avisos.dosesExpiradas()).isEmpty();
    }

    @Test
    void depoisDaToleranciaMarcaPerdidaEAvisaAFamilia() {
        relogio.definir(sp(2026, 11, 11, 8, 31));

        processarPerdidas();
        enviarTudo();

        assertThat(dose.getStatus()).isEqualTo(StatusDose.PERDIDA);
        assertThat(carteiro.enviados()).extracting(EnviadorFalso.Enviado::para)
                .containsExactlyInAnyOrder("felipe@exemplo.com", "ana@exemplo.com"); // Carlos não recebe alertas
        assertThat(carteiro.enviados()).allSatisfy(e -> assertThat(e.assunto()).startsWith("⚠️ Dose não confirmada"));
    }

    @Test
    void alertaDePerdidaNaoSeRepete() {
        relogio.definir(sp(2026, 11, 11, 8, 31));
        processarPerdidas();
        relogio.definir(sp(2026, 11, 11, 8, 32));
        processarPerdidas();
        enviarTudo();

        assertThat(carteiro.enviados()).hasSize(2);
    }

    @Test
    void doseTomadaNuncaViraPerdida() {
        dose.marcarTomada(felipe, sp(2026, 11, 11, 8, 10), sp(2026, 11, 11, 8, 10));
        relogio.definir(sp(2026, 11, 11, 9, 0));

        assertThat(avisos.dosesExpiradas()).isEmpty();
        assertThat(dose.getStatus()).isEqualTo(StatusDose.TOMADA);
    }

    @Test
    void doseEsquecidaHaDiasEhMarcadaMasSemAlerta() {
        // Ex.: o servidor ficou dois dias fora do ar. Avisar agora só assustaria.
        relogio.definir(sp(2026, 11, 13, 9, 0));

        processarPerdidas();
        enviarTudo();

        assertThat(dose.getStatus()).isEqualTo(StatusDose.PERDIDA);
        assertThat(carteiro.enviados()).isEmpty();
    }

    @Test
    void quemTomouAtrasadoPodeCorrigirDepoisDoAlerta() {
        relogio.definir(sp(2026, 11, 11, 8, 31));
        processarPerdidas();

        Instant agora = sp(2026, 11, 11, 8, 40);
        dose.marcarTomada(felipe, sp(2026, 11, 11, 8, 35), agora);

        assertThat(dose.getStatus()).isEqualTo(StatusDose.TOMADA);
    }

    private void processarPerdidas() {
        for (UUID id : avisos.dosesExpiradas()) {
            avisos.registrarPerdida(id);
        }
    }

    private void enviarTudo() {
        for (UUID id : despacho.pendentes()) {
            despacho.despachar(id);
        }
    }
}
