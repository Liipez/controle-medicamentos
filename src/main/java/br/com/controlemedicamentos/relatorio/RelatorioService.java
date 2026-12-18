package br.com.controlemedicamentos.relatorio;

import br.com.controlemedicamentos.compartilhado.RegraNegocioException;
import br.com.controlemedicamentos.dose.Dose;
import br.com.controlemedicamentos.dose.DoseRepository;
import br.com.controlemedicamentos.paciente.AcessoPacienteService;
import br.com.controlemedicamentos.paciente.Paciente;
import br.com.controlemedicamentos.paciente.VinculoCuidado;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class RelatorioService {

    static final int DIAS_PADRAO = 30;
    static final int DIAS_MAXIMO = 366;

    private final AcessoPacienteService acesso;
    private final DoseRepository doses;
    private final Clock relogio;

    public RelatorioService(AcessoPacienteService acesso, DoseRepository doses, Clock relogio) {
        this.acesso = acesso;
        this.doses = doses;
        this.relogio = relogio;
    }

    /**
     * Monta o relatório de {@code de} até {@code ate}, os dois dias inclusive, no fuso do paciente.
     * Sem datas: os últimos 30 dias, terminando hoje.
     */
    @Transactional(readOnly = true)
    public RelatorioAdesao montar(UUID usuarioId, UUID pacienteId, LocalDate de, LocalDate ate) {
        VinculoCuidado vinculo = acesso.exigirAcesso(usuarioId, pacienteId);
        Paciente paciente = vinculo.getPaciente();
        ZoneId fuso = paciente.getFusoHorario();
        Instant agora = relogio.instant();

        if (ate == null) {
            ate = de == null ? LocalDate.ofInstant(agora, fuso) : de.plusDays(DIAS_PADRAO - 1);
        }
        if (de == null) {
            de = ate.minusDays(DIAS_PADRAO - 1);
        }
        if (de.isAfter(ate)) {
            throw new RegraNegocioException("A data inicial (de) precisa ser antes da final (ate)");
        }
        if (ChronoUnit.DAYS.between(de, ate) + 1 > DIAS_MAXIMO) {
            throw new RegraNegocioException("O período pode ter no máximo " + DIAS_MAXIMO + " dias");
        }

        Instant inicio = de.atStartOfDay(fuso).toInstant();
        Instant fim = ate.plusDays(1).atStartOfDay(fuso).toInstant();
        List<Dose> lista = doses.findDoPacienteNoPeriodo(pacienteId, inicio, fim);

        Map<String, List<Dose>> agrupadas = lista.stream().collect(Collectors.groupingBy(
                d -> d.getPosologia().getMedicamento().getNome(), LinkedHashMap::new, Collectors.toList()));
        List<RelatorioAdesao.PorMedicamento> porMedicamento = agrupadas.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.comparing(String::toLowerCase)))
                .map(e -> new RelatorioAdesao.PorMedicamento(e.getKey(), ResumoAdesao.de(e.getValue())))
                .toList();

        return new RelatorioAdesao(paciente.getNome(), fuso, de, ate, vinculo.getUsuario().getNome(), agora,
                ResumoAdesao.de(lista), porMedicamento, lista);
    }
}
