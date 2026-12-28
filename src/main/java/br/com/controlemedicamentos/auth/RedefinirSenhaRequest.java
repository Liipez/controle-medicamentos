package br.com.controlemedicamentos.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RedefinirSenhaRequest(
        @NotBlank @Size(max = 100)
        String token,
        // 72 é o limite do BCrypt (igual ao cadastro)
        @NotBlank @Size(min = 8, max = 72)
        @Schema(example = "uma-senha-nova-e-forte")
        String novaSenha
) {
}
