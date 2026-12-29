package br.com.controlemedicamentos.posologia;

import br.com.controlemedicamentos.compartilhado.RecursoNaoEncontradoException;
import br.com.controlemedicamentos.compartilhado.RegraNegocioException;
import br.com.controlemedicamentos.dose.DoseRepository;
import br.com.controlemedicamentos.dose.GeradorDeDosesService;
import br.com.controlemedicamentos.dose.StatusDose;
import br.com.controlemedicamentos.historico.DetalheEvento;
import br.com.controlemedicamentos.historico.HistoricoService;
import br.com.controlemedicamentos.historico.TextoReceita;
import br.com.controlemedicamentos.historico.TipoEvento;
import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.medicamento.MedicamentoRepository;
import br.com.controlemedicamentos.paciente.AcessoPacienteService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Service
public class PosologiaService {

    private final PosologiaRepository posologias;
    private final MedicamentoRepository medicamentos;
    private final DoseRepository doses;
    private final GeradorDeDosesService gerador;
    private final AcessoPacienteService acesso;
    private final Clock relogio;

    private final HistoricoService historico;

    public PosologiaService(PosologiaRepository posologias, MedicamentoRepository medicamentos, DoseRepository doses,
                            GeradorDeDosesService gerador, AcessoPacienteService acesso, HistoricoService historico,
                            Clock relogio) {
        this.historico = historico;
        this.posologias = posologias;
        this.medicamentos = medicamentos;
        this.doses = doses;
        this.gerador = gerador;
        this.acesso = acesso;
        this.relogio = relogio;
    }

    /** Cadastra a receita e já cria as doses dos próximos dias. */
    @Transactional
    public PosologiaResponse criar(UUID usuarioId, UUID medicamentoId, PosologiaRequest req) {
        Medicamento med = medicamentoVisivel(usuarioId, medicamentoId);
        acesso.exigirEdicao(usuarioId, med.getPaciente().getId());
        if (!med.isAtivo()) {
            throw new RegraNegocioException("Este medicamento foi desativado");
        }
        ZoneId fuso = med.getPaciente().getFusoHorario();
        LocalDate inicio = req.dataInicio() != null ? req.dataInicio() : LocalDate.ofInstant(relogio.instant(), fuso);
        Posologia nova = montar(med, req, inicio);
        evento(med, TipoEvento.RECEITA_CADASTRADA, usuarioId, TextoReceita.de(nova));
        return salvarEGerar(nova);
    }

    private void evento(Medicamento med, TipoEvento tipo, UUID usuarioId, String texto) {
        historico.registrar(med.getPaciente(), tipo, usuarioId, DetalheEvento.remedio(med, texto), relogio.instant());
    }

    /**
     * Muda a receita a partir de agora: encerra a antiga (as doses futuras não registradas somem)
     * e cria a nova, numa transação só. O que já foi registrado não muda. A nova não começa
     * antes de hoje.
     */
    @Transactional
    public PosologiaResponse editar(UUID usuarioId, UUID posologiaId, PosologiaRequest req) {
        Posologia antiga = posologias.findById(posologiaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Posologia não encontrada"));
        Medicamento med = antiga.getMedicamento();
        try {
            acesso.exigirEdicao(usuarioId, med.getPaciente().getId());
        } catch (RecursoNaoEncontradoException e) {
            throw new RecursoNaoEncontradoException("Posologia não encontrada");
        }
        if (!antiga.isAtiva()) {
            throw new RegraNegocioException("Esta receita já foi encerrada");
        }
        ZoneId fuso = med.getPaciente().getFusoHorario();
        LocalDate hoje = LocalDate.ofInstant(relogio.instant(), fuso);
        LocalDate inicio = req.dataInicio() != null && req.dataInicio().isAfter(hoje) ? req.dataInicio() : hoje;

        // Monta (e valida) a nova antes de encerrar a antiga: dado errado não deixa o remédio sem receita.
        Posologia nova = montar(med, req, inicio);
        antiga.encerrar();
        doses.excluirPendentesFuturas(antiga.getId(), relogio.instant());
        evento(med, TipoEvento.RECEITA_MUDOU, usuarioId, TextoReceita.de(nova));
        return salvarEGerar(nova);
    }

    private Posologia montar(Medicamento med, PosologiaRequest req, LocalDate inicio) {
        ZoneId fuso = med.getPaciente().getFusoHorario();
        Posologia nova = switch (req.tipo()) {
            case HORARIOS_FIXOS -> {
                if (req.horarios() == null || req.horarios().isEmpty()) {
                    throw new RegraNegocioException("Informe os horários (ex.: [\"08:00\", \"20:00\"])");
                }
                if (req.intervaloHoras() != null || req.horarioInicio() != null) {
                    throw new RegraNegocioException("intervaloHoras e horarioInicio são só para o tipo INTERVALO");
                }
                yield Posologia.horariosFixos(med, req.quantidadePorDose(), req.horarios(), inicio, req.dataFim(), fuso);
            }
            case INTERVALO -> {
                if (req.intervaloHoras() == null || req.horarioInicio() == null) {
                    throw new RegraNegocioException("Informe intervaloHoras e horarioInicio (ex.: 8 e \"06:00\")");
                }
                if (req.horarios() != null && !req.horarios().isEmpty()) {
                    throw new RegraNegocioException("horarios é só para o tipo HORARIOS_FIXOS");
                }
                yield Posologia.aCadaHoras(med, req.quantidadePorDose(), req.intervaloHoras(), req.horarioInicio(),
                        inicio, req.dataFim(), fuso);
            }
        };
        if (req.toleranciaMinutos() != null) {
            nova.alterarTolerancia(req.toleranciaMinutos());
        }
        return nova;
    }

    private PosologiaResponse salvarEGerar(Posologia nova) {
        Posologia salva = posologias.save(nova);
        gerador.gerarParaPosologia(salva.getId());
        return resposta(salva);
    }

    @Transactional(readOnly = true)
    public List<PosologiaResponse> listar(UUID usuarioId, UUID medicamentoId) {
        medicamentoVisivel(usuarioId, medicamentoId);
        return posologias.findByMedicamentoIdOrderByAtivaDescDataInicioDesc(medicamentoId).stream()
                .map(this::resposta)
                .toList();
    }

    /**
     * Encerra a receita (o médico suspendeu, o tratamento acabou...). As doses futuras
     * ainda não registradas somem; o histórico (tomadas, puladas, perdidas) fica.
     */
    @Transactional
    public PosologiaResponse encerrar(UUID usuarioId, UUID posologiaId) {
        Posologia p = posologias.findById(posologiaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Posologia não encontrada"));
        UUID pacienteId = p.getMedicamento().getPaciente().getId();
        try {
            acesso.exigirEdicao(usuarioId, pacienteId);
        } catch (RecursoNaoEncontradoException e) {
            throw new RecursoNaoEncontradoException("Posologia não encontrada");
        }
        if (!p.isAtiva()) {
            throw new RegraNegocioException("Esta posologia já foi encerrada");
        }
        p.encerrar();
        doses.excluirPendentesFuturas(posologiaId, relogio.instant());
        evento(p.getMedicamento(), TipoEvento.RECEITA_ENCERRADA, usuarioId, null);
        return resposta(posologias.findById(posologiaId).orElseThrow());
    }

    /** 404 tanto se o medicamento não existe quanto se o usuário não tem acesso ao paciente dele. */
    private Medicamento medicamentoVisivel(UUID usuarioId, UUID medicamentoId) {
        Medicamento med = medicamentos.findById(medicamentoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Medicamento não encontrado"));
        try {
            acesso.exigirAcesso(usuarioId, med.getPaciente().getId());
        } catch (RecursoNaoEncontradoException e) {
            throw new RecursoNaoEncontradoException("Medicamento não encontrado");
        }
        return med;
    }

    private PosologiaResponse resposta(Posologia p) {
        Instant agora = relogio.instant();
        ZoneId fuso = p.getFusoHorario();
        List<OffsetDateTime> proximas = doses
                .findTop5ByPosologiaIdAndStatusAndAgendadaParaGreaterThanEqualOrderByAgendadaPara(
                        p.getId(), StatusDose.PENDENTE, agora)
                .stream()
                .map(d -> d.getAgendadaPara().atZone(fuso).toOffsetDateTime())
                .toList();
        return PosologiaResponse.de(p, proximas);
    }
}
