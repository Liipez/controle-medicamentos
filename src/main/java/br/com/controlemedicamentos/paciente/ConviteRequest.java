package br.com.controlemedicamentos.paciente;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Convite para alguém (que já tem conta no app) ajudar a cuidar do paciente. */
public record ConviteRequest(
        @NotBlank @Email
        @Schema(example = "ana@exemplo.com")
        String email,

        @NotNull
        @Schema(description = "CUIDADOR, FAMILIAR ou PROPRIO_PACIENTE (a pessoa cuidada, com a conta dela)", example = "FAMILIAR")
        PapelVinculo papel,

        @Schema(description = "Pode cadastrar e alterar remédios, receitas e estoque", example = "false")
        boolean podeEditar,

        @Schema(description = "Pode marcar doses como tomadas/puladas", example = "true")
        boolean podeRegistrarDose,

        @Schema(description = "Recebe os alertas de dose perdida e estoque acabando", example = "true")
        boolean recebeAlertas
) {
    public ConviteRequest {
        email = email == null ? null : email.trim();
    }
}
