package br.com.controlemedicamentos.relatorio;

import br.com.controlemedicamentos.medicamento.MedicamentoResponse;
import br.com.controlemedicamentos.medicamento.UnidadeMedida;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * O "painel" do paciente: como está a adesão nos últimos dias, dia a dia e por remédio,
 * e quais remédios estão acabando. É o que a tela inicial do app mostra.
 */
public record PainelResponse(
        UUID pacienteId,
        String paciente,
        LocalDate de,
        LocalDate ate,
        Numeros geral,
        /** Um item por dia do período, inclusive os dias sem nenhuma dose (para o gráfico não ter buracos). */
        List<Dia> porDia,
        List<Remedio> porMedicamento,
        List<EstoqueBaixo> estoqueBaixo) {

    /**
     * Contagens + adesão em porcentagem inteira (0 a 100).
     * {@code adesao} é nula quando nenhuma dose venceu ainda: não dá para dizer 0% nem 100%.
     */
    public record Numeros(int total, int tomadas, int puladas, int perdidas, int pendentes, Integer adesao) {
        static Numeros de(ResumoAdesao r) {
            Integer pct = r.adesao().isPresent() ? (int) Math.round(r.adesao().getAsDouble() * 100) : null;
            return new Numeros(r.total(), r.tomadas(), r.puladas(), r.perdidas(), r.pendentes(), pct);
        }
    }

    public record Dia(LocalDate data, Numeros numeros) {
    }

    public record Remedio(String medicamento, Numeros numeros) {
    }

    public record EstoqueBaixo(UUID medicamentoId, String nome, BigDecimal quantidade, UnidadeMedida unidade,
                               Long diasRestantes) {
        static EstoqueBaixo de(MedicamentoResponse m) {
            return new EstoqueBaixo(m.id(), m.nome(), m.estoque(), m.unidade(), m.diasRestantes());
        }
    }
}
