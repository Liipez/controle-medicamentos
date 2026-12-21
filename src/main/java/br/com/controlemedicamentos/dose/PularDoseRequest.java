package br.com.controlemedicamentos.dose;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** O motivo é obrigatório: é o que o médico vai querer saber no relatório. */
public record PularDoseRequest(
        @NotBlank @Size(max = 255)
        @Schema(example = "Pressão estava baixa (9 por 6)")
        String motivo
) {
}
