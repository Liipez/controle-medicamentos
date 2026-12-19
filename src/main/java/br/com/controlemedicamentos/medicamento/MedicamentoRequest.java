package br.com.controlemedicamentos.medicamento;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Os limites de tamanho batem com as colunas da tabela (V3). */
public record MedicamentoRequest(
        @NotBlank @Size(max = 150)
        @Schema(example = "Losartana")
        String nome,

        @NotNull
        @Schema(example = "COMPRIMIDO")
        UnidadeMedida unidade,

        @Size(max = 150)
        @Schema(example = "Losartana potássica")
        String principioAtivo,

        @Size(max = 50)
        @Schema(example = "50mg")
        String concentracao,

        @Size(max = 30)
        @Schema(example = "comprimido revestido")
        String formaFarmaceutica,

        @Size(max = 500)
        @Schema(example = "Tomar em jejum")
        String instrucoes,

        /** Quanto já tem em casa ao cadastrar. Opcional: sem isso o estoque começa em zero. */
        @PositiveOrZero @Digits(integer = 8, fraction = 2)
        @Schema(example = "30")
        BigDecimal estoqueInicial
) {
    public MedicamentoRequest {
        nome = nome == null ? null : nome.trim();
    }
}
