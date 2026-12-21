package br.com.controlemedicamentos.medicamento;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** "Chegou remédio": comprou uma caixa, pegou no posto... */
public record EntradaEstoqueRequest(
        @NotNull @Positive @Digits(integer = 8, fraction = 2)
        @Schema(example = "30")
        BigDecimal quantidade,

        @Size(max = 255)
        @Schema(example = "Caixa comprada na farmácia")
        String observacao
) {
}
