package br.com.controlemedicamentos.paciente;

import java.util.UUID;
import java.time.LocalDate;

public record PacienteResponse(UUID id,String nome, LocalDate dataNascimento, String observacoes) {
    public static PacienteResponse de(Paciente p){
        return new PacienteResponse(p.getId(), p.getNome(), p.getDataNascimento(), p.getObservacoes());
    }

}
