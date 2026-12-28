package br.com.controlemedicamentos.paciente;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Um paciente, com o papel e as permissões de quem pergunta: o app usa isso para mostrar
 * ou esconder os botões de editar, excluir e marcar dose.
 */
public record PacienteResponse(UUID id, String nome, LocalDate dataNascimento, String observacoes,
                               PapelVinculo meuPapel, boolean podeEditar, boolean podeRegistrarDose) {

    public static PacienteResponse de(Paciente p, VinculoCuidado meu) {
        return new PacienteResponse(p.getId(), p.getNome(), p.getDataNascimento(), p.getObservacoes(),
                meu.getPapel(), meu.isPodeEditar(), meu.isPodeRegistrarDose());
    }
}
