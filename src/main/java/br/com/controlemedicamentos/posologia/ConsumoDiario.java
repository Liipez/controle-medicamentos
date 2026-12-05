package br.com.controlemedicamentos.posologia;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Optional;

/**
 * Quanto de um medicamento é consumido por dia, somando as posologias ativas.
 *
 * <p>Ex.: "1 comprimido às 8h e às 20h" = 2/dia; "meio comprimido de 8 em 8h" = 1,5/dia.
 */
public record ConsumoDiario(BigDecimal porDia) {

    public static ConsumoDiario de(Collection<Posologia> posologias, LocalDate hoje) {
        BigDecimal total = BigDecimal.ZERO;
        for (Posologia p : posologias) {
            boolean vigente = p.isAtiva() && (p.getDataFim() == null || !p.getDataFim().isBefore(hoje));
            if (vigente) {
                total = total.add(p.getQuantidadePorDose().multiply(dosesPorDia(p)));
            }
        }
        return new ConsumoDiario(total);
    }

    static BigDecimal dosesPorDia(Posologia p) {
        return switch (p.getTipo()) {
            case HORARIOS_FIXOS -> BigDecimal.valueOf(p.getHorarios().size());
            case INTERVALO -> BigDecimal.valueOf(24).divide(BigDecimal.valueOf(p.getIntervaloHoras()), 4, RoundingMode.HALF_UP);
        };
    }

    /** Dias inteiros que o saldo ainda cobre (arredondado para baixo). Vazio se não há consumo. */
    public Optional<Long> diasRestantes(BigDecimal saldo) {
        if (porDia.signum() <= 0) {
            return Optional.empty();
        }
        return Optional.of(saldo.divide(porDia, 0, RoundingMode.FLOOR).longValue());
    }
}
