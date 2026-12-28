package br.com.controlemedicamentos.push;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** O que o navegador devolve ao aceitar os avisos (PushSubscription.toJSON()). */
public record InscricaoRequest(
        @NotBlank @Size(max = 1000)
        @Schema(example = "https://fcm.googleapis.com/fcm/send/abc123")
        String endpoint,

        @NotNull @Valid
        Chaves keys
) {
    public record Chaves(
            @NotBlank @Size(max = 200) String p256dh,
            @NotBlank @Size(max = 100) String auth) {
    }
}
