package br.com.controlemedicamentos.relatorio;

import br.com.controlemedicamentos.compartilhado.RegraNegocioException;
import br.com.controlemedicamentos.medicamento.MedicamentoRepository;
import br.com.controlemedicamentos.paciente.AcessoPacienteService;
import br.com.controlemedicamentos.paciente.Paciente;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.UUID;

@Service
public class CalendarioService {

    private final RelatorioService relatorios;
    private final MedicamentoRepository medicamentos;
    private final AcessoPacienteService acesso;
    private final Clock relogio;

    public CalendarioService(RelatorioService relatorios, MedicamentoRepository medicamentos,
                             AcessoPacienteService acesso, Clock relogio) {
        this.relatorios = relatorios;
        this.medicamentos = medicamentos;
        this.acesso = acesso;
        this.relogio = relogio;
    }

    /** Sem {@code mes}: o mês atual, no fuso do paciente. */
    @Transactional(readOnly = true)
    public CalendarioResponse montar(UUID usuarioId, UUID pacienteId, YearMonth mes) {
        Paciente paciente = acesso.exigirAcesso(usuarioId, pacienteId).getPaciente();
        ZoneId fuso = paciente.getFusoHorario();
        YearMonth mesAtual = YearMonth.from(LocalDate.ofInstant(relogio.instant(), fuso));
        YearMonth alvo = mes == null ? mesAtual : mes;
        if (alvo.isAfter(mesAtual)) {
            throw new RegraNegocioException("Esse mês ainda não chegou");
        }
        YearMonth primeiro = medicamentos.primeiroCadastro(pacienteId)
                .map(i -> YearMonth.from(i.atZone(fuso)))
                .filter(m -> m.isBefore(mesAtual))
                .orElse(mesAtual);

        LocalDate de = alvo.atDay(1);
        LocalDate ate = alvo.atEndOfMonth();
        RelatorioAdesao r = relatorios.montar(usuarioId, pacienteId, de, ate);
        return new CalendarioResponse(alvo, primeiro, mesAtual, PainelService.porDia(r.doses(), fuso, de, ate));
    }
}
