package br.com.controlemedicamentos.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CadastroRequest(
        @NotBlank @Size(max = 120)
        @Schema(example = "Felipe Souza")
        String nome,

        @NotBlank @Email @Size(max = 254)
        @Schema(example = "felipe@exemplo.com")
        String email,

        // 72 é o limite do BCrypt: acima disso o resto da senha seria ignorado
        @NotBlank @Size(min = 8, max = 72)
        @Schema(example = "uma-senha-forte")
        String senha,

        @AssertTrue(message = "é preciso aceitar os termos de uso")
        boolean aceitouTermosDeUso,

        @AssertTrue(message = "é preciso consentir com o tratamento de dados de saúde")
        boolean aceitouTratamentoDadosSaude
) {
    /** Tira espaços antes da validação: e-mail copiado e colado costuma vir com espaço sobrando. */
    public CadastroRequest {
        nome = nome == null ? null : nome.trim();
        email = email == null ? null : email.trim();
    }
}
