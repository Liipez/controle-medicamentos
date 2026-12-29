package br.com.controlemedicamentos.relatorio;

import br.com.controlemedicamentos.compartilhado.RegraNegocioException;
import br.com.controlemedicamentos.dose.Dose;
import br.com.controlemedicamentos.medicamento.MedicamentoResponse;
import br.com.controlemedicamentos.medicamento.MedicamentoService;
import br.com.controlemedicamentos.paciente.AcessoPacienteService;
import br.com.controlemedicamentos.paciente.Paciente;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Monta o painel reaproveitando as contas do relatório em PDF (mesmos números nos dois lugares). */
@Service
public class PainelService {

    static final int DIAS_PADRAO = 7;
    static final int DIAS_MAXIMO = 90;

    private final AcessoPacienteService acesso;
    private final RelatorioService relatorios;
    private final MedicamentoService medicamentos;
    private final Clock relogio;

    public PainelService(AcessoPacienteService acesso, RelatorioService relatorios,
                         MedicamentoService medicamentos, Clock relogio) {
        this.acesso = acesso;
        this.relatorios = relatorios;
        this.medicamentos = medicamentos;
        this.relogio = relogio;
    }

    /** Os últimos {@code dias} dias, terminando hoje (no fuso do paciente). */
    @Transactional(readOnly = true)
    public PainelResponse montar(UUID usuarioId, UUID pacienteId, Integer dias) {
        int n = dias == null ? DIAS_PADRAO : dias;
        if (n < 1 || n > DIAS_MAXIMO) {
            throw new RegraNegocioException("Escolha entre 1 e " + DIAS_MAXIMO + " dias");
        }
        Paciente paciente = acesso.exigirAcesso(usuarioId, pacienteId).getPaciente();
        ZoneId fuso = paciente.getFusoHorario();
        LocalDate ate = LocalDate.ofInstant(relogio.instant(), fuso);
        LocalDate de = ate.minusDays(n - 1);

        RelatorioAdesao r = relatorios.montar(usuarioId, pacienteId, de, ate);

        List<PainelResponse.Dia> porDia = porDia(r.doses(), fuso, de, ate);

        List<PainelResponse.Remedio> porMedicamento = r.porMedicamento().stream()
                .map(p -> new PainelResponse.Remedio(p.medicamento(), PainelResponse.Numeros.de(p.resumo())))
                .toList();

        List<PainelResponse.EstoqueBaixo> estoqueBaixo = medicamentos.listar(usuarioId, pacienteId, false).stream()
                .filter(MedicamentoResponse::estoqueBaixo)
                .sorted(Comparator.comparing(MedicamentoResponse::diasRestantes))
                .map(PainelResponse.EstoqueBaixo::de)
                .toList();

        return new PainelResponse(pacienteId, paciente.getNome(), de, ate,
                PainelResponse.Numeros.de(r.geral()), porDia, porMedicamento, estoqueBaixo);
    }

    /** Um item por dia de {@code de} a {@code ate}, inclusive os dias sem dose; o dia é o do fuso do paciente. */
    static List<PainelResponse.Dia> porDia(List<Dose> doses, ZoneId fuso, LocalDate de, LocalDate ate) {
        Map<LocalDate, List<Dose>> doDia = doses.stream().collect(Collectors.groupingBy(
                d -> LocalDate.ofInstant(d.getAgendadaPara(), fuso)));
        List<PainelResponse.Dia> dias = new ArrayList<>();
        for (LocalDate dia = de; !dia.isAfter(ate); dia = dia.plusDays(1)) {
            dias.add(new PainelResponse.Dia(dia,
                    PainelResponse.Numeros.de(ResumoAdesao.de(doDia.getOrDefault(dia, List.of())))));
        }
        return dias;
    }
}
