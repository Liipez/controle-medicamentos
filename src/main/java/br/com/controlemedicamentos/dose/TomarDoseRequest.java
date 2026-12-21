package br.com.controlemedicamentos.dose;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;

/** Corpo opcional: sem {@code tomadaEm}, vale "agora". */
public record TomarDoseRequest(
        @Schema(description = "Quando tomou de fato, se foi antes de registrar", example = "2026-12-05T08:10:00-03:00")
        OffsetDateTime tomadaEm
) {
}
