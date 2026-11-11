package br.com.controlemedicamentos.posologia;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * Transforma a REGRA da posologia em horários concretos.
 *
 * <p>Ex.: "1 comprimido às 08:00 e às 20:00" + janela de 2 dias →
 * [dia1 08:00, dia1 20:00, dia2 08:00, dia2 20:00], em {@link Instant} (UTC).
 *
 * <p>A janela é semiaberta: inclui {@code de}, exclui {@code ate}. Assim, gerar
 * [seg, ter) e depois [ter, qua) dá exatamente o mesmo que [seg, qua): nenhuma
 * dose é duplicada nem pulada na emenda entre janelas.
 *
 * <p>Classe pura (sem banco, sem Spring): fácil de testar com qualquer data e fuso.
 */
public final class CalculadoraHorarios {

    private CalculadoraHorarios() {
    }

    public static List<Instant> horariosEntre(Posologia posologia, Instant de, Instant ate) {
        ZoneId fuso = posologia.getFusoHorario();

        // Período de validade do tratamento, no relógio do paciente:
        // da meia-noite do dia de início até a meia-noite seguinte ao dia de fim.
        Instant inicioTratamento = posologia.getDataInicio().atStartOfDay(fuso).toInstant();
        Instant fimTratamento = posologia.getDataFim() == null
                ? Instant.MAX
                : posologia.getDataFim().plusDays(1).atStartOfDay(fuso).toInstant();

        Instant inicio = max(de, inicioTratamento);
        Instant fim = min(ate, fimTratamento);
        if (!inicio.isBefore(fim)) {
            return List.of();
        }

        return switch (posologia.getTipo()) {
            case HORARIOS_FIXOS -> horariosFixos(posologia, fuso, inicio, fim);
            case INTERVALO -> intervalo(posologia, fuso, inicio, fim);
        };
    }

    /**
     * "às 08:00 e às 20:00": para cada dia da janela, cada horário no relógio local.
     * Se o fuso tiver horário de verão, 08:00 continua sendo 08:00 no relógio da pessoa.
     */
    private static List<Instant> horariosFixos(Posologia posologia, ZoneId fuso, Instant inicio, Instant fim) {
        List<Instant> resultado = new ArrayList<>();
        LocalDate dia = inicio.atZone(fuso).toLocalDate();
        LocalDate ultimoDia = fim.atZone(fuso).toLocalDate();

        for (; !dia.isAfter(ultimoDia); dia = dia.plusDays(1)) {
            for (LocalTime horario : posologia.getHorarios()) {
                // atZone resolve horários que não existem/repetem na troca de horário de verão
                Instant instante = dia.atTime(horario).atZone(fuso).toInstant();
                if (!instante.isBefore(inicio) && instante.isBefore(fim)) {
                    resultado.add(instante);
                }
            }
        }
        return resultado;
    }

    /**
     * "a cada 8 horas, começando às 06:00": uma sequência fixa a partir da primeira dose
     * do tratamento (âncora). O intervalo é tempo real decorrido: 8h são sempre 8h,
     * mesmo que o relógio mude por horário de verão.
     */
    private static List<Instant> intervalo(Posologia posologia, ZoneId fuso, Instant inicio, Instant fim) {
        Instant ancora = posologia.getDataInicio().atTime(posologia.getHorarioInicio()).atZone(fuso).toInstant();
        Duration passo = Duration.ofHours(posologia.getIntervaloHoras());

        // Pula direto para a primeira dose >= inicio, sem iterar desde a âncora.
        long pulos = 0;
        if (inicio.isAfter(ancora)) {
            long decorrido = Duration.between(ancora, inicio).toMillis();
            long passoMs = passo.toMillis();
            pulos = (decorrido + passoMs - 1) / passoMs; // divisão arredondando para cima
        }

        List<Instant> resultado = new ArrayList<>();
        for (Instant t = ancora.plus(passo.multipliedBy(pulos)); t.isBefore(fim); t = t.plus(passo)) {
            resultado.add(t);
        }
        return resultado;
    }

    private static Instant max(Instant a, Instant b) {
        return a.isAfter(b) ? a : b;
    }

    private static Instant min(Instant a, Instant b) {
        return a.isBefore(b) ? a : b;
    }
}
