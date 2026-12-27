package br.com.controlemedicamentos.paciente;

import br.com.controlemedicamentos.usuario.Usuario;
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
        Instant aceitoEm,
        /** Convite para quem ainda não tem conta: nome e usuarioId vêm vazios, e email é o convidado. */
        boolean semConta
) {

    public static VinculoResponse de(VinculoCuidado v) {
        Usuario u = v.getUsuario();
        return new VinculoResponse(v.getId(), v.getPaciente().getId(), v.getPaciente().getNome(),
                u == null ? null : u.getId(), u == null ? null : u.getNome(),
                u == null ? v.getEmailConvidado() : u.getEmail(), v.getPapel(),
                v.getStatus(), v.isPodeEditar(), v.isPodeRegistrarDose(), v.isRecebeAlertas(),
                v.getConvidadoPor() == null ? null : v.getConvidadoPor().getNome(),
                v.getCriadoEm(), v.getAceitoEm(), u == null);
    }
}
