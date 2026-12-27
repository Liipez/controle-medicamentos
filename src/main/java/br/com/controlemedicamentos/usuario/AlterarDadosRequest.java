package br.com.controlemedicamentos.usuario;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Mudar nome e e-mail. A senha atual só é pedida quando o e-mail muda. */
public record AlterarDadosRequest(
        @NotBlank @Size(max = 120)
        @Schema(example = "Felipe Souza")
        String nome,
        @NotBlank @Email @Size(max = 254)
        @Schema(example = "felipe@exemplo.com")
        String email,
        @Schema(example = "minha-senha-123")
        String senhaAtual
) {
    public AlterarDadosRequest {
        nome = nome == null ? null : nome.trim();
        email = email == null ? null : email.trim();
    }
}
