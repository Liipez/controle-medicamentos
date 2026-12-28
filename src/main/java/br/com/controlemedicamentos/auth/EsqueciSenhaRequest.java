package br.com.controlemedicamentos.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EsqueciSenhaRequest(
        @NotBlank @Size(max = 254)
        @Schema(example = "felipe@exemplo.com")
        String email
) {
}
