package br.com.controlemedicamentos.medicamento;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Corrigir um remédio. Igual ao cadastro, sem o estoque inicial: o estoque se corrige
 * pela tela do estoque, com motivo, para o histórico ficar certo.
 */
public record MedicamentoEdicaoRequest(
        @NotBlank @Size(max = 150)
        @Schema(example = "Losartana")
        String nome,
        @NotNull
        @Schema(example = "COMPRIMIDO")
        UnidadeMedida unidade,
        @Size(max = 150)
        String principioAtivo,
        @Size(max = 50)
        @Schema(example = "50mg")
        String concentracao,
        @Size(max = 30)
        String formaFarmaceutica,
        @Size(max = 500)
        @Schema(example = "Tomar em jejum")
        String instrucoes
) {
    public MedicamentoEdicaoRequest {
        nome = nome == null ? null : nome.trim();
    }
}
