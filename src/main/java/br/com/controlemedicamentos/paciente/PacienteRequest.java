package br.com.controlemedicamentos.paciente;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record PacienteRequest(
        @NotBlank @Size(max = 120)
        @Schema(example = "Maria da Silva")
        String nome,

        @PastOrPresent
        @Schema(example = "1945-03-10")
        LocalDate dataNascimento,

        @Size(max = 1000)
        @Schema(example = "Hipertensa. Alergia a dipirona.")
        String observacoes,

        @Schema(description = "Os remédios são de quem está cadastrando (só vale ao criar)", example = "false")
        Boolean paraMim
) {
    public boolean ehParaMim() {
        return Boolean.TRUE.equals(paraMim);
    }
}