package br.com.controlemedicamentos.posologia;

import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.medicamento.UnidadeMedida;
import br.com.controlemedicamentos.paciente.Paciente;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ConsumoDiarioTest {

    static final ZoneId SP = ZoneId.of("America/Sao_Paulo");
    static final LocalDate HOJE = LocalDate.of(2026, 11, 11);
    static final Medicamento MED = new Medicamento(new Paciente("Maria", null), "Losartana", UnidadeMedida.COMPRIMIDO);

    @Test
    void somaHorariosFixosEIntervalos() {
        Posologia duasVezes = Posologia.horariosFixos(MED, BigDecimal.ONE,
                List.of(LocalTime.of(8, 0), LocalTime.of(20, 0)), HOJE, null, SP);       // 2/dia
        Posologia meioDe8em8 = Posologia.aCadaHoras(MED, new BigDecimal("0.5"), 8,
                LocalTime.of(6, 0), HOJE, null, SP);                                     // 1,5/dia

        ConsumoDiario c = ConsumoDiario.de(List.of(duasVezes, meioDe8em8), HOJE);

        assertThat(c.porDia()).isEqualByComparingTo("3.5");
        assertThat(c.diasRestantes(new BigDecimal("14"))).contains(4L); // 14 / 3,5
    }

    @Test
    void ignoraPosologiaEncerradaOuQueJaTerminou() {
        Posologia encerrada = Posologia.horariosFixos(MED, BigDecimal.ONE, List.of(LocalTime.of(8, 0)), HOJE, null, SP);
        encerrada.encerrar();
        Posologia terminou = Posologia.horariosFixos(MED, BigDecimal.ONE, List.of(LocalTime.of(8, 0)),
                HOJE.minusDays(10), HOJE.minusDays(1), SP);

        ConsumoDiario c = ConsumoDiario.de(List.of(encerrada, terminou), HOJE);

        assertThat(c.porDia()).isEqualByComparingTo("0");
        assertThat(c.diasRestantes(BigDecimal.TEN)).isEmpty();
    }

    @Test
    void diasRestantesArredondaParaBaixo() {
        ConsumoDiario doisPorDia = new ConsumoDiario(new BigDecimal("2"));

        assertThat(doisPorDia.diasRestantes(new BigDecimal("5"))).contains(2L);
        assertThat(doisPorDia.diasRestantes(BigDecimal.ONE)).contains(0L);
    }
}
