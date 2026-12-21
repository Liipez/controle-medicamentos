package br.com.controlemedicamentos.medicamento;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Com quantos dias de antecedência avisar que o remédio está acabando. */
public record AvisoEstoqueRequest(
        @NotNull @Min(1) @Max(60)
        @Schema(example = "7")
        Integer diasParaAviso
) {
}
