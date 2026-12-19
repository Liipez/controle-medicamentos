package br.com.controlemedicamentos.medicamento;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Correção manual: contou a cartela e o número não bate, caiu um comprimido no chão...
 * Positivo soma, negativo subtrai. O motivo é obrigatório porque fica no histórico.
 */
public record AjusteEstoqueRequest(
        @NotNull @Digits(integer = 8, fraction = 2)
        @Schema(example = "-2")
        BigDecimal quantidade,

        @NotBlank @Size(max = 255)
        @Schema(example = "Contei a cartela: tinha 2 a menos")
        String motivo
) {
}
