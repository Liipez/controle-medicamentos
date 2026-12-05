package br.com.controlemedicamentos.relatorio;

import br.com.controlemedicamentos.dose.Dose;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/** Tudo o que vai no relatório, já calculado. O PDF só desenha isto. */
public record RelatorioAdesao(
        String paciente,
        ZoneId fuso,
        LocalDate de,
        LocalDate ate,
        String geradoPor,
        Instant geradoEm,
        ResumoAdesao geral,
        List<PorMedicamento> porMedicamento,
        List<Dose> doses) {

    public record PorMedicamento(String medicamento, ResumoAdesao resumo) {
    }
}
