package br.com.controlemedicamentos.paciente;

import java.time.Instant;
import java.util.UUID;

/** Uma pessoa no "círculo de cuidado" de um paciente (ou um convite para entrar nele). */
public record VinculoResponse(
        UUID id,
        UUID pacienteId,
        String paciente,
        UUID usuarioId,
        String nome,
        String email,
        PapelVinculo papel,
        StatusVinculo status,
        boolean podeEditar,
        boolean podeRegistrarDose,
        boolean recebeAlertas,
        String convidadoPor,
        Instant criadoEm,
        Instant aceitoEm
) {

    public static VinculoResponse de(VinculoCuidado v) {
        return new VinculoResponse(v.getId(), v.getPaciente().getId(), v.getPaciente().getNome(),
                v.getUsuario().getId(), v.getUsuario().getNome(), v.getUsuario().getEmail(), v.getPapel(),
                v.getStatus(), v.isPodeEditar(), v.isPodeRegistrarDose(), v.isRecebeAlertas(),
                v.getConvidadoPor() == null ? null : v.getConvidadoPor().getNome(),
                v.getCriadoEm(), v.getAceitoEm());
    }
}
