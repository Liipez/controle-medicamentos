package br.com.controlemedicamentos.notificacao;

import br.com.controlemedicamentos.Cenario;
import br.com.controlemedicamentos.EnviadorFalso;
import br.com.controlemedicamentos.IntegracaoTest;
import br.com.controlemedicamentos.RelogioDeTeste;
import br.com.controlemedicamentos.dose.Dose;
import br.com.controlemedicamentos.dose.DoseRepository;
import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.paciente.Paciente;
import br.com.controlemedicamentos.posologia.Posologia;
import br.com.controlemedicamentos.usuario.Usuario;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static br.com.controlemedicamentos.Cenario.sp;
import static org.assertj.core.api.Assertions.assertThat;

/** Reserva (sem duplicar), envio, falha e reenvio de notificações. */
@IntegracaoTest
@Transactional
class NotificacaoIT {

    @Autowired Cenario cenario;
    @Autowired NotificacaoService notificacoes;
    @Autowired DespachoNotificacoes despacho;
    @Autowired NotificacaoRepository repositorio;
    @Autowired DoseRepository doses;
    @Autowired EnviadorFalso carteiro;
    @Autowired RelogioDeTeste relogio;

    Usuario felipe;
    Usuario ana;
    Medicamento losartana;
    Dose dose;

    @BeforeEach
    void setUp() {
        carteiro.limpar();
        relogio.definir(sp(2026, 11, 11, 8, 0));
        felipe = cenario.usuario("Felipe", "felipe@exemplo.com");
        ana = cenario.usuario("Ana", "ana@exemplo.com");
        Paciente maria = cenario.paciente("Dona Maria", felipe);
        losartana = cenario.medicamento(maria, "Losartana 50mg");
        Posologia p = cenario.horarios(losartana, LocalDate.of(2026, 11, 1), LocalTime.of(8, 0));
        dose = doses.save(new Dose(p, sp(2026, 11, 11, 8, 0)));
    }

    @AfterEach
    void tearDown() {
        relogio.voltarAoNormal();
        carteiro.limpar();
    }

    @Test
    void pedirOMesmoAvisoDuasVezesNaoDuplica() {
        assertThat(notificacoes.notificarDose(TipoNotificacao.LEMBRETE_DOSE, dose, List.of(felipe, ana))).isEqualTo(2);
        assertThat(notificacoes.notificarDose(TipoNotificacao.LEMBRETE_DOSE, dose, List.of(felipe, ana))).isZero();
    }

    @Test
    void lembreteETipoDiferenteSaoAvisosDiferentes() {
        notificacoes.notificarDose(TipoNotificacao.LEMBRETE_DOSE, dose, List.of(felipe));
        assertThat(notificacoes.notificarDose(TipoNotificacao.DOSE_PERDIDA, dose, List.of(felipe))).isEqualTo(1);
    }

    @Test
    void despachoEnviaComTextoNoHorarioLocalEMarcaComoEnviada() {
        notificacoes.notificarDose(TipoNotificacao.LEMBRETE_DOSE, dose, List.of(felipe));

        enviarTudo();

        assertThat(carteiro.enviados()).singleElement().satisfies(e -> {
            assertThat(e.para()).isEqualTo("felipe@exemplo.com");
            assertThat(e.assunto()).contains("08:00", "Losartana 50mg", "Dona Maria");
            assertThat(e.texto()).contains("1 comprimido às 08:00");
        });
        assertThat(repositorio.findAll()).singleElement()
                .satisfies(n -> assertThat(n.getStatus()).isEqualTo(StatusNotificacao.ENVIADA));
    }

    @Test
    void alertaDeDosePerdidaTemTextoProprio() {
        notificacoes.notificarDose(TipoNotificacao.DOSE_PERDIDA, dose, List.of(ana));

        enviarTudo();

        assertThat(carteiro.enviados()).singleElement().satisfies(e -> {
            assertThat(e.assunto()).startsWith("⚠️ Dose não confirmada");
            assertThat(e.texto()).contains("11/11 às 08:00", "não foi confirmada");
        });
    }

    @Test
    void seOEmailFalhaTentaDeNovoDepois() {
        notificacoes.notificarDose(TipoNotificacao.LEMBRETE_DOSE, dose, List.of(felipe));
        carteiro.falharProximas(1);

        enviarTudo();
        Notificacao n = repositorio.findAll().getFirst();
        assertThat(n.getStatus()).isEqualTo(StatusNotificacao.FALHOU);
        assertThat(n.getUltimoErro()).contains("fora do ar");

        enviarTudo(); // próxima rodada do "carteiro"
        assertThat(n.getStatus()).isEqualTo(StatusNotificacao.ENVIADA);
        assertThat(n.getTentativas()).isEqualTo(2);
        assertThat(carteiro.enviados()).hasSize(1);
    }

    @Test
    void desisteDepoisDoLimiteDeTentativas() {
        notificacoes.notificarDose(TipoNotificacao.LEMBRETE_DOSE, dose, List.of(felipe));
        carteiro.falharProximas(100);

        for (int i = 0; i < 10; i++) {
            enviarTudo();
        }

        assertThat(repositorio.findAll().getFirst().getTentativas()).isEqualTo(5);
        assertThat(despacho.pendentes()).isEmpty();
    }

    @Test
    void enviadaNaoEhEnviadaDeNovo() {
        notificacoes.notificarDose(TipoNotificacao.LEMBRETE_DOSE, dose, List.of(felipe));
        enviarTudo();
        enviarTudo();

        assertThat(carteiro.enviados()).hasSize(1);
    }

    @Test
    void usuarioDesativadoNaoRecebe() {
        ana.desativar();

        assertThat(notificacoes.notificarDose(TipoNotificacao.LEMBRETE_DOSE, dose, List.of(felipe, ana))).isEqualTo(1);
    }

    @Test
    void estoqueBaixoMostraSaldoEDiasRestantes() {
        cenario.estoque(losartana, 3, felipe); // 1 por dia → 3 dias

        notificacoes.notificarEstoqueBaixo(losartana, List.of(felipe), LocalDate.of(2026, 11, 11));
        assertThat(notificacoes.notificarEstoqueBaixo(losartana, List.of(felipe), LocalDate.of(2026, 11, 11))).isZero();
        enviarTudo();

        assertThat(carteiro.enviados()).singleElement().satisfies(e -> {
            assertThat(e.assunto()).startsWith("📦 Estoque acabando");
            assertThat(e.texto()).contains("restam 3 comprimidos (cerca de 3 dias)");
        });
    }

    private void enviarTudo() {
        for (UUID id : despacho.pendentes()) {
            despacho.despachar(id);
        }
    }
}
