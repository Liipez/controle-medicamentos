package br.com.controlemedicamentos.dose;

import br.com.controlemedicamentos.compartilhado.RegraNegocioException;
import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.medicamento.UnidadeMedida;
import br.com.controlemedicamentos.paciente.Paciente;
import br.com.controlemedicamentos.posologia.Posologia;
import br.com.controlemedicamentos.usuario.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static br.com.controlemedicamentos.compartilhado.Fusos.PADRAO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Regras de transição de status, sem banco. */
class DoseTest {

    static final Instant AGENDADA = Instant.parse("2026-11-11T11:00:00Z");

    Usuario cuidador;
    Dose dose;

    @BeforeEach
    void setUp() {
        cuidador = new Usuario("Felipe", "felipe@exemplo.com", "{bcrypt}hash");
        Medicamento med = new Medicamento(new Paciente("Dona Maria", null), "Losartana", UnidadeMedida.COMPRIMIDO);
        Posologia posologia = Posologia.horariosFixos(med, BigDecimal.ONE, List.of(LocalTime.of(8, 0)),
                LocalDate.of(2026, 11, 1), null, PADRAO); // tolerância padrão: 30 min
        dose = new Dose(posologia, AGENDADA);
    }

    @Test
    void copiaQuantidadeEPacienteDaPosologia() {
        assertThat(dose.getQuantidade()).isEqualByComparingTo("1");
        assertThat(dose.getPaciente().getNome()).isEqualTo("Dona Maria");
        assertThat(dose.getStatus()).isEqualTo(StatusDose.PENDENTE);
    }

    @Test
    void marcarTomadaRegistraQuemEQuando() {
        Instant tomou = AGENDADA.plusSeconds(300);
        Instant agora = AGENDADA.plusSeconds(600);

        dose.marcarTomada(cuidador, tomou, agora);

        assertThat(dose.getStatus()).isEqualTo(StatusDose.TOMADA);
        assertThat(dose.getTomadaEm()).isEqualTo(tomou);
        assertThat(dose.getRegistradaEm()).isEqualTo(agora);
        assertThat(dose.getRegistradaPor()).isSameAs(cuidador);
    }

    @Test
    void naoAceitaHorarioDeTomadaNoFuturo() {
        assertThatThrownBy(() -> dose.marcarTomada(cuidador, AGENDADA.plusSeconds(600), AGENDADA))
                .isInstanceOf(RegraNegocioException.class);
    }

    @Test
    void naoViraPerdidaDentroDaTolerancia() {
        assertThat(dose.marcarPerdidaSeExpirou(AGENDADA.plusSeconds(29 * 60))).isFalse();
        assertThat(dose.getStatus()).isEqualTo(StatusDose.PENDENTE);
    }

    @Test
    void viraPerdidaDepoisDaTolerancia() {
        assertThat(dose.marcarPerdidaSeExpirou(AGENDADA.plusSeconds(31 * 60))).isTrue();
        assertThat(dose.getStatus()).isEqualTo(StatusDose.PERDIDA);
    }

    @Test
    void perdidaPodeSerCorrigidaParaTomadaSeTomouAtrasado() {
        dose.marcarPerdidaSeExpirou(AGENDADA.plusSeconds(31 * 60));

        dose.marcarTomada(cuidador, AGENDADA.plusSeconds(40 * 60), AGENDADA.plusSeconds(45 * 60));

        assertThat(dose.getStatus()).isEqualTo(StatusDose.TOMADA);
    }

    @Test
    void doseTomadaNaoPodeSerPulada() {
        dose.marcarTomada(cuidador, AGENDADA, AGENDADA);

        assertThatThrownBy(() -> dose.marcarPulada(cuidador, "engano", AGENDADA))
                .isInstanceOf(RegraNegocioException.class);
    }

    @Test
    void jobNaoSobrescreveDoseJaRegistrada() {
        dose.marcarPulada(cuidador, "enjoo", AGENDADA);

        assertThat(dose.marcarPerdidaSeExpirou(AGENDADA.plusSeconds(3600))).isFalse();
        assertThat(dose.getStatus()).isEqualTo(StatusDose.PULADA);
    }
}
