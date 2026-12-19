package br.com.controlemedicamentos.dose;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** As doses de um paciente num dia (no fuso dele), em ordem de horário. */
public record AgendaResponse(
        UUID pacienteId,
        String paciente,
        LocalDate data,
        String fusoHorario,
        Resumo resumo,
        List<DoseResponse> doses
) {

    public record Resumo(int total, int tomadas, int puladas, int perdidas, int pendentes, int atrasadas) {

        static Resumo de(List<DoseResponse> doses) {
            int t = 0, p = 0, x = 0, pend = 0, atr = 0;
            for (DoseResponse d : doses) {
                switch (d.status()) {
                    case TOMADA -> t++;
                    case PULADA -> p++;
                    case PERDIDA -> x++;
                    case PENDENTE -> pend++;
                }
                if (d.atrasada()) {
                    atr++;
                }
            }
            return new Resumo(doses.size(), t, p, x, pend, atr);
        }
    }
}
