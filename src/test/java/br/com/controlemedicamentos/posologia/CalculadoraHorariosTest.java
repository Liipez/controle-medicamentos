package br.com.controlemedicamentos.posologia;

import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.medicamento.UnidadeMedida;
import br.com.controlemedicamentos.paciente.Paciente;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CalculadoraHorariosTest {

    static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");
    static final ZoneId NOVA_YORK = ZoneId.of("America/New_York");
    static final Medicamento MED = new Medicamento(new Paciente("Dona Maria", null), "Losartana", UnidadeMedida.COMPRIMIDO);

    @Nested
    class HorariosFixos {

        @Test
        void oitoEVinteHorasPorDoisDias() {
            Posologia p = fixos(List.of(LocalTime.of(8, 0), LocalTime.of(20, 0)), dia(10), null, SAO_PAULO);

            List<Instant> horarios = CalculadoraHorarios.horariosEntre(p, sp(10, 0, 0), sp(12, 0, 0));

            assertThat(emSaoPaulo(horarios)).containsExactly(
                    "2026-11-10T08:00", "2026-11-10T20:00",
                    "2026-11-11T08:00", "2026-11-11T20:00");
            // 08:00 em São Paulo (UTC-3) é 11:00 em UTC
            assertThat(horarios.get(0)).isEqualTo(Instant.parse("2026-11-10T11:00:00Z"));
        }

        @Test
        void naoGeraAntesDoInicioNemDepoisDoFimDoTratamento() {
            // Tratamento só nos dias 11 e 12
            Posologia p = fixos(List.of(LocalTime.of(8, 0)), dia(11), dia(12), SAO_PAULO);

            List<Instant> horarios = CalculadoraHorarios.horariosEntre(p, sp(1, 0, 0), sp(30, 0, 0));

            assertThat(emSaoPaulo(horarios)).containsExactly("2026-11-11T08:00", "2026-11-12T08:00");
        }

        @Test
        void horarioDeVeraoNaoMudaOHorarioNoRelogioDaPessoa() {
            // Nos EUA o horário de verão termina em 01/11/2026: UTC-4 vira UTC-5.
            Posologia p = Posologia.horariosFixos(MED, BigDecimal.ONE, List.of(LocalTime.of(8, 0)),
                    LocalDate.of(2026, 10, 31), null, NOVA_YORK);

            List<Instant> horarios = CalculadoraHorarios.horariosEntre(p,
                    Instant.parse("2026-10-31T00:00:00Z"), Instant.parse("2026-11-02T23:00:00Z"));

            // Sempre 08:00 no relógio de Nova York...
            assertThat(horarios).allSatisfy(h -> assertThat(h.atZone(NOVA_YORK).toLocalTime()).isEqualTo(LocalTime.of(8, 0)));
            // ...mesmo que em UTC a hora mude.
            assertThat(horarios).containsExactly(
                    Instant.parse("2026-10-31T12:00:00Z"),
                    Instant.parse("2026-11-01T13:00:00Z"),
                    Instant.parse("2026-11-02T13:00:00Z"));
        }
    }

    @Nested
    class Intervalo {

        @Test
        void deOitoEmOitoHorasComecandoAsSeis() {
            Posologia p = intervalo(8, LocalTime.of(6, 0), dia(10), null);

            List<Instant> horarios = CalculadoraHorarios.horariosEntre(p, sp(10, 0, 0), sp(11, 0, 0));

            assertThat(emSaoPaulo(horarios)).containsExactly(
                    "2026-11-10T06:00", "2026-11-10T14:00", "2026-11-10T22:00");
        }

        @Test
        void aCadaOitoHorasPorSeteDiasDaVinteEUmaDoses() {
            Posologia p = intervalo(8, LocalTime.of(6, 0), dia(10), dia(16)); // 10 a 16 = 7 dias

            List<Instant> horarios = CalculadoraHorarios.horariosEntre(p, sp(1, 0, 0), sp(30, 0, 0));

            assertThat(horarios).hasSize(21);
            assertThat(emSaoPaulo(horarios)).first().isEqualTo("2026-11-10T06:00");
            assertThat(emSaoPaulo(horarios)).last().isEqualTo("2026-11-16T22:00");
        }

        @Test
        void intervaloQueNaoDivideODiaAtravessaOsDiasCorretamente() {
            // A cada 36h: 06:00 do dia 10, 18:00 do dia 11, 06:00 do dia 13...
            Posologia p = intervalo(36, LocalTime.of(6, 0), dia(10), null);

            List<Instant> horarios = CalculadoraHorarios.horariosEntre(p, sp(10, 0, 0), sp(14, 0, 0));

            assertThat(emSaoPaulo(horarios)).containsExactly(
                    "2026-11-10T06:00", "2026-11-11T18:00", "2026-11-13T06:00");
        }

        @Test
        void janelaNoMeioDoTratamentoContinuaASequenciaOriginal() {
            // Começou dia 10 às 06:00. Pedindo a partir do dia 20 às 07:00, a próxima é 14:00
            // (a sequência 06-14-22 se mantém; não "recomeça" às 07:00).
            Posologia p = intervalo(8, LocalTime.of(6, 0), dia(10), null);

            List<Instant> horarios = CalculadoraHorarios.horariosEntre(p, sp(20, 7, 0), sp(21, 0, 0));

            assertThat(emSaoPaulo(horarios)).containsExactly("2026-11-20T14:00", "2026-11-20T22:00");
        }
    }

    @Nested
    class Janela {

        @Test
        void incluiOInicioEExcluiOFim() {
            Posologia p = fixos(List.of(LocalTime.of(8, 0)), dia(10), null, SAO_PAULO);

            // Janela exatamente de 08:00 do dia 10 até 08:00 do dia 11
            List<Instant> horarios = CalculadoraHorarios.horariosEntre(p, sp(10, 8, 0), sp(11, 8, 0));

            assertThat(emSaoPaulo(horarios)).containsExactly("2026-11-10T08:00");
        }

        @Test
        void janelasEmendadasDaoOMesmoResultadoQueUmaJanelaSo() {
            // Garantia central da janela deslizante: gerar em pedaços não duplica nem pula dose.
            Posologia p = intervalo(7, LocalTime.of(5, 30), dia(10), null);
            Instant a = sp(10, 0, 0);
            Instant b = sp(12, 13, 17);
            Instant c = sp(15, 0, 0);

            List<Instant> emPedacos = new ArrayList<>(CalculadoraHorarios.horariosEntre(p, a, b));
            emPedacos.addAll(CalculadoraHorarios.horariosEntre(p, b, c));

            assertThat(emPedacos).isEqualTo(CalculadoraHorarios.horariosEntre(p, a, c));
        }

        @Test
        void janelaVaziaOuInvertidaNaoGeraNada() {
            Posologia p = fixos(List.of(LocalTime.of(8, 0)), dia(10), null, SAO_PAULO);

            assertThat(CalculadoraHorarios.horariosEntre(p, sp(11, 0, 0), sp(11, 0, 0))).isEmpty();
            assertThat(CalculadoraHorarios.horariosEntre(p, sp(12, 0, 0), sp(11, 0, 0))).isEmpty();
        }
    }

    // ---- utilitários ----------------------------------------------------------

    static LocalDate dia(int diaDeNovembro) {
        return LocalDate.of(2026, 11, diaDeNovembro);
    }

    static Instant sp(int diaDeNovembro, int hora, int minuto) {
        return LocalDateTime.of(2026, 11, diaDeNovembro, hora, minuto).atZone(SAO_PAULO).toInstant();
    }

    static List<String> emSaoPaulo(List<Instant> horarios) {
        return horarios.stream().map(h -> h.atZone(SAO_PAULO).toLocalDateTime().toString()).toList();
    }

    static Posologia fixos(List<LocalTime> horarios, LocalDate inicio, LocalDate fim, ZoneId fuso) {
        return Posologia.horariosFixos(MED, BigDecimal.ONE, horarios, inicio, fim, fuso);
    }

    static Posologia intervalo(int horas, LocalTime primeira, LocalDate inicio, LocalDate fim) {
        return Posologia.aCadaHoras(MED, BigDecimal.ONE, horas, primeira, inicio, fim, SAO_PAULO);
    }
}
