package br.com.controlemedicamentos.paciente;

import io.swagger.v3.oas.annotations.media.Schema;

public record PermissoesRequest(
        @Schema(example = "false") boolean podeEditar,
        @Schema(example = "true") boolean podeRegistrarDose,
        @Schema(example = "true") boolean recebeAlertas
) {
}
