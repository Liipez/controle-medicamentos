package br.com.controlemedicamentos.posologia;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record PosologiaResponse(
        UUID id,
        UUID medicamentoId,
        TipoPosologia tipo,
        BigDecimal quantidadePorDose,
        Integer intervaloHoras,
        LocalTime horarioInicio,
        List<LocalTime> horarios,
        LocalDate dataInicio,
        LocalDate dataFim,
        String fusoHorario,
        int toleranciaMinutos,
        boolean ativa,
        /** Próximas doses já no calendário, no horário do paciente. */
        List<OffsetDateTime> proximasDoses
) {

    public static PosologiaResponse de(Posologia p, List<OffsetDateTime> proximasDoses) {
        return new PosologiaResponse(p.getId(), p.getMedicamento().getId(), p.getTipo(), p.getQuantidadePorDose(),
                p.getIntervaloHoras(), p.getHorarioInicio(), List.copyOf(p.getHorarios()), p.getDataInicio(),
                p.getDataFim(), p.getFusoHorario().getId(), p.getToleranciaMinutos(), p.isAtiva(), proximasDoses);
    }
}
