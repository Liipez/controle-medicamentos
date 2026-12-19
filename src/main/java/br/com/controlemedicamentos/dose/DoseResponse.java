package br.com.controlemedicamentos.dose;

import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.medicamento.UnidadeMedida;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.UUID;

/** Uma dose como aparece na agenda: horários no fuso do paciente. */
public record DoseResponse(
        UUID id,
        UUID medicamentoId,
        String medicamento,
        String concentracao,
        String instrucoes,
        BigDecimal quantidade,
        UnidadeMedida unidade,
        OffsetDateTime horario,
        StatusDose status,
        /** Pendente e já passou do horário (mas ainda dentro da tolerância). */
        boolean atrasada,
        OffsetDateTime tomadaEm,
        String registradaPor,
        String observacao
) {

    public static DoseResponse de(Dose d, ZoneId fuso, Instant agora) {
        Medicamento med = d.getPosologia().getMedicamento();
        boolean atrasada = d.getStatus() == StatusDose.PENDENTE && agora.isAfter(d.getAgendadaPara());
        return new DoseResponse(d.getId(), med.getId(), med.getNome(), med.getConcentracao(), med.getInstrucoes(),
                d.getQuantidade(), med.getUnidade(), local(d.getAgendadaPara(), fuso), d.getStatus(), atrasada,
                local(d.getTomadaEm(), fuso),
                d.getRegistradaPor() == null ? null : d.getRegistradaPor().getNome(),
                d.getObservacao());
    }

    private static OffsetDateTime local(Instant instante, ZoneId fuso) {
        return instante == null ? null : instante.atZone(fuso).toOffsetDateTime();
    }
}
