package br.com.controlemedicamentos.privacidade;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/** Pedir a senha de novo evita que alguém apague a conta com um celular desbloqueado. */
public record ExcluirContaRequest(
        @Schema(example = "minha-senha-123") @NotBlank String senha) {
}
