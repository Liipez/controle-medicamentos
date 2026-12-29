package br.com.controlemedicamentos.historico;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Uma linha do histórico: quando (no fuso do paciente), o dia para agrupar e a frase pronta. */
public record EventoResponse(UUID id, OffsetDateTime quando, LocalDate dia, String frase) {
}
