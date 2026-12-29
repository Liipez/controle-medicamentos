package br.com.controlemedicamentos.historico;

import java.util.List;

/** Uma página do histórico (até 50); {@code temMais} diz se há mais antigos. */
public record HistoricoResponse(List<EventoResponse> eventos, boolean temMais) {
}
