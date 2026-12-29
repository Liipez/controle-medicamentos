package br.com.controlemedicamentos.dose;

import br.com.controlemedicamentos.compartilhado.RecursoNaoEncontradoException;
import br.com.controlemedicamentos.compartilhado.RegraNegocioException;
import br.com.controlemedicamentos.historico.DetalheEvento;
import br.com.controlemedicamentos.historico.FrasesEvento;
import br.com.controlemedicamentos.historico.HistoricoService;
import br.com.controlemedicamentos.historico.TipoEvento;
import br.com.controlemedicamentos.medicamento.Estoque;
import br.com.controlemedicamentos.medicamento.EstoqueRepository;
import br.com.controlemedicamentos.medicamento.MovimentacaoEstoque;
import br.com.controlemedicamentos.medicamento.MovimentacaoEstoqueRepository;
import br.com.controlemedicamentos.medicamento.TipoMovimentacao;
import br.com.controlemedicamentos.paciente.AcessoPacienteService;
import br.com.controlemedicamentos.paciente.Paciente;
import br.com.controlemedicamentos.paciente.PacienteRepository;
import br.com.controlemedicamentos.usuario.Usuario;
import br.com.controlemedicamentos.usuario.UsuarioRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/** A agenda do dia e o registro de cada dose (tomei / pulei). */
@Service
public class DoseService {

    /** Dá para registrar uma dose um pouco antes do horário (ex.: tomou às 7h a dose das 8h), não um dia antes. */
    static final Duration ANTECEDENCIA_MAXIMA = Duration.ofHours(6);

    private final DoseRepository doses;
    private final PacienteRepository pacientes;
    private final EstoqueRepository estoques;
    private final MovimentacaoEstoqueRepository movimentacoes;
    private final UsuarioRepository usuarios;
    private final AcessoPacienteService acesso;
    private final Clock relogio;

    private final HistoricoService historico;

    public DoseService(DoseRepository doses, PacienteRepository pacientes, EstoqueRepository estoques,
                       MovimentacaoEstoqueRepository movimentacoes, UsuarioRepository usuarios,
                       AcessoPacienteService acesso, HistoricoService historico, Clock relogio) {
        this.historico = historico;
        this.doses = doses;
        this.pacientes = pacientes;
        this.estoques = estoques;
        this.movimentacoes = movimentacoes;
        this.usuarios = usuarios;
        this.acesso = acesso;
        this.relogio = relogio;
    }

    /** Agenda de um paciente num dia. Sem data: hoje, no fuso do paciente. */
    @Transactional(readOnly = true)
    public AgendaResponse agenda(UUID usuarioId, UUID pacienteId, LocalDate data) {
        Paciente paciente = acesso.exigirAcesso(usuarioId, pacienteId).getPaciente();
        return agendaDe(paciente, data);
    }

    /** A tela inicial do cuidador: a agenda do dia de todos os pacientes que ele acompanha. */
    @Transactional(readOnly = true)
    public List<AgendaResponse> agendaDeTodos(UUID usuarioId, LocalDate data) {
        return pacientes.findVisiveisPor(usuarioId).stream()
                .map(p -> agendaDe(p, data))
                .toList();
    }

    @Transactional
    public RegistroDoseResponse tomar(UUID usuarioId, UUID doseId, TomarDoseRequest req) {
        Dose dose = registravel(usuarioId, doseId);
        Instant agora = relogio.instant();
        Instant tomadaEm = req == null || req.tomadaEm() == null ? agora : req.tomadaEm().toInstant();
        Usuario quem = usuarios.getReferenceById(usuarioId);

        dose.marcarTomada(quem, tomadaEm, agora);
        String outroHorario = Duration.between(tomadaEm, agora).abs().compareTo(Duration.ofMinutes(1)) > 0
                ? "tomou às " + FrasesEvento.hora(tomadaEm, dose.getPaciente().getFusoHorario())
                : null;
        historico.registrar(dose.getPaciente(), TipoEvento.DOSE_TOMADA, quem, DetalheEvento.dose(dose, outroHorario), agora);

        // Baixa no estoque. Se não tiver o suficiente, a dose vale do mesmo jeito:
        // o idoso tomou, e o que está errado é o estoque registrado (avisamos).
        Estoque estoque = estoques.findById(dose.getPosologia().getMedicamento().getId()).orElse(null);
        String aviso = null;
        if (estoque != null && !movimentacoes.temBaixaAtiva(dose.getId())) {
            if (estoque.getQuantidade().compareTo(dose.getQuantidade()) >= 0) {
                movimentacoes.save(MovimentacaoEstoque.baixaDose(estoque, dose, quem));
            } else {
                aviso = "O estoque registrado não tinha o suficiente para esta dose. Lance a entrada do remédio.";
            }
        }
        BigDecimal restante = estoque == null ? null : estoque.getQuantidade();
        return new RegistroDoseResponse(resposta(dose, agora), restante, aviso);
    }

    @Transactional
    public RegistroDoseResponse pular(UUID usuarioId, UUID doseId, PularDoseRequest req) {
        Dose dose = registravel(usuarioId, doseId);
        Instant agora = relogio.instant();
        Usuario quem = usuarios.getReferenceById(usuarioId);
        dose.marcarPulada(quem, req.motivo().trim(), agora);
        historico.registrar(dose.getPaciente(), TipoEvento.DOSE_PULADA, quem,
                DetalheEvento.dose(dose, req.motivo().trim()), agora);
        BigDecimal restante = estoques.findById(dose.getPosologia().getMedicamento().getId())
                .map(Estoque::getQuantidade).orElse(null);
        return new RegistroDoseResponse(resposta(dose, agora), restante, null);
    }

    /**
     * Desfaz o Tomei / Pulei. Se a dose tinha dado baixa, devolve ao estoque com um estorno
     * (o histórico mostra as duas coisas). Só até o fim do dia seguinte ao horário da dose,
     * para ninguém mexer no histórico antigo.
     */
    @Transactional
    public RegistroDoseResponse desfazer(UUID usuarioId, UUID doseId) {
        Dose dose = comPermissaoDeRegistrar(usuarioId, doseId);
        Instant agora = relogio.instant();
        ZoneId fuso = dose.getPaciente().getFusoHorario();
        Instant limite = LocalDate.ofInstant(dose.getAgendadaPara(), fuso).plusDays(2).atStartOfDay(fuso).toInstant();
        if (!agora.isBefore(limite)) {
            throw new RegraNegocioException("Só dá para desfazer até o fim do dia seguinte");
        }

        dose.desfazer(agora);
        historico.registrar(dose.getPaciente(), TipoEvento.DOSE_DESFEITA, usuarios.getReferenceById(usuarioId),
                DetalheEvento.dose(dose, null), agora);

        Estoque estoque = estoques.findById(dose.getPosologia().getMedicamento().getId()).orElse(null);
        if (estoque != null && movimentacoes.temBaixaAtiva(dose.getId())) {
            movimentacoes.save(MovimentacaoEstoque.estornoDose(estoque, dose, usuarios.getReferenceById(usuarioId)));
        }
        BigDecimal restante = estoque == null ? null : estoque.getQuantidade();
        return new RegistroDoseResponse(resposta(dose, agora), restante, null);
    }

    private AgendaResponse agendaDe(Paciente paciente, LocalDate data) {
        ZoneId fuso = paciente.getFusoHorario();
        Instant agora = relogio.instant();
        LocalDate dia = data != null ? data : LocalDate.ofInstant(agora, fuso);
        Instant inicio = dia.atStartOfDay(fuso).toInstant();
        Instant fim = dia.plusDays(1).atStartOfDay(fuso).toInstant();

        List<DoseResponse> lista = doses.findDoPacienteNoPeriodo(paciente.getId(), inicio, fim).stream()
                .map(d -> DoseResponse.de(d, fuso, agora))
                .toList();
        return new AgendaResponse(paciente.getId(), paciente.getNome(), dia, fuso.getId(),
                AgendaResponse.Resumo.de(lista), lista);
    }

    /** 404 sem vínculo (a dose "não existe"), 403 com vínculo mas sem permissão de registrar. */
    private Dose registravel(UUID usuarioId, UUID doseId) {
        Dose dose = comPermissaoDeRegistrar(usuarioId, doseId);
        if (dose.getAgendadaPara().isAfter(relogio.instant().plus(ANTECEDENCIA_MAXIMA))) {
            throw new RegraNegocioException("Esta dose ainda está longe do horário; registre mais perto da hora");
        }
        return dose;
    }

    private Dose comPermissaoDeRegistrar(UUID usuarioId, UUID doseId) {
        Dose dose = doses.findById(doseId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Dose não encontrada"));
        UUID pacienteId = dose.getPaciente().getId();
        try {
            acesso.exigirAcesso(usuarioId, pacienteId);
        } catch (RecursoNaoEncontradoException e) {
            throw new RecursoNaoEncontradoException("Dose não encontrada");
        }
        acesso.exigirRegistroDeDose(usuarioId, pacienteId);
        return dose;
    }

    private static DoseResponse resposta(Dose dose, Instant agora) {
        return DoseResponse.de(dose, dose.getPaciente().getFusoHorario(), agora);
    }
}
