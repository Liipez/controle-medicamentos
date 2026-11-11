package br.com.controlemedicamentos.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank @Schema(example = "felipe@exemplo.com") String email,
        @NotBlank @Schema(example = "uma-senha-forte") String senha
) {
    public LoginRequest {
        email = email == null ? null : email.trim();
    }
}
