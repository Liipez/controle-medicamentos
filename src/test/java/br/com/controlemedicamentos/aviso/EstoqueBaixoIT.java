package br.com.controlemedicamentos.aviso;

import br.com.controlemedicamentos.Cenario;
import br.com.controlemedicamentos.EnviadorFalso;
import br.com.controlemedicamentos.IntegracaoTest;
import br.com.controlemedicamentos.RelogioDeTeste;
import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.notificacao.DespachoNotificacoes;
import br.com.controlemedicamentos.paciente.Paciente;
import br.com.controlemedicamentos.paciente.PapelVinculo;
import br.com.controlemedicamentos.usuario.Usuario;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import static br.com.controlemedicamentos.Cenario.sp;
import static org.assertj.core.api.Assertions.assertThat;

/** Dona Maria toma 2 comprimidos de Losartana por dia (08:00 e 20:00). Aviso com 5 dias ou menos. */
@IntegracaoTest
@Transactional
class EstoqueBaixoIT {

    @Autowired Cenario cenario;
    @Autowired EstoqueBaixoService estoqueBaixo;
    @Autowired DespachoNotificacoes despacho;
    @Autowired EnviadorFalso carteiro;
    @Autowired RelogioDeTeste relogio;

    Usuario felipe;
    Paciente maria;
    Medicamento losartana;

    @BeforeEach
    void setUp() {
        carteiro.limpar();
        relogio.definir(sp(2026, 11, 11, 9, 7));
        felipe = cenario.usuario("Felipe", "felipe@exemplo.com");
        maria = cenario.paciente("Dona Maria", felipe);
        cenario.vinculo(cenario.usuario("Ana", "ana@exemplo.com"), maria, PapelVinculo.FAMILIAR, false, true);
        cenario.vinculo(cenario.usuario("Carlos", "carlos@exemplo.com"), maria, PapelVinculo.CUIDADOR, true, false);
        losartana = cenario.medicamento(maria, "Losartana 50mg");
        cenario.horarios(losartana, LocalDate.of(2026, 11, 1), LocalTime.of(8, 0), LocalTime.of(20, 0));
    }

    @AfterEach
    void tearDown() {
        relogio.voltarAoNormal();
        carteiro.limpar();
    }

    @Test
    void comCincoDiasOuMenosAvisaAFamilia() {
        cenario.estoque(losartana, 10, felipe); // 10 / 2 por dia = 5 dias

        estoqueBaixo.verificar();
        enviarTudo();

        assertThat(carteiro.enviados()).extracting(EnviadorFalso.Enviado::para)
                .containsExactlyInAnyOrder("felipe@exemplo.com", "ana@exemplo.com");
        assertThat(carteiro.enviados().getFirst().texto()).contains("restam 10 comprimidos (cerca de 5 dias)");
    }

    @Test
    void comEstoqueFolgadoNaoAvisa() {
        cenario.estoque(losartana, 12, felipe); // 6 dias

        assertThat(estoqueBaixo.verificar()).isZero();
    }

    @Test
    void avisaUmaVezPorDia() {
        cenario.estoque(losartana, 4, felipe);

        assertThat(estoqueBaixo.verificar()).isEqualTo(2);
        assertThat(estoqueBaixo.verificar()).isZero();

        relogio.avancar(Duration.ofDays(1));
        assertThat(estoqueBaixo.verificar()).isEqualTo(2);
    }

    @Test
    void estoqueZeradoDizQueAcabou() {
        cenario.estoque(losartana, 0, felipe);

        estoqueBaixo.verificar();
        enviarTudo();

        assertThat(carteiro.enviados().getFirst().texto()).contains("Losartana 50mg de Dona Maria acabou.");
    }

    @Test
    void medicamentoSemReceitaAtivaNaoGeraAviso() {
        Medicamento dipirona = cenario.medicamento(maria, "Dipirona"); // "se precisar": sem posologia
        cenario.estoque(dipirona, 1, felipe);

        assertThat(estoqueBaixo.verificar()).isZero();
    }

    @Test
    void medicamentoDesativadoNaoGeraAviso() {
        cenario.estoque(losartana, 2, felipe);
        losartana.desativar();

        assertThat(estoqueBaixo.verificar()).isZero();
    }

    private void enviarTudo() {
        for (UUID id : despacho.pendentes()) {
            despacho.despachar(id);
        }
    }
}
