package br.com.controlemedicamentos.medicamento;

import br.com.controlemedicamentos.compartilhado.RegraNegocioException;
import br.com.controlemedicamentos.dose.DoseRepository;
import br.com.controlemedicamentos.historico.DetalheEvento;
import br.com.controlemedicamentos.historico.HistoricoService;
import br.com.controlemedicamentos.historico.TipoEvento;
import br.com.controlemedicamentos.notificacao.ConsultaEstoque;
import br.com.controlemedicamentos.paciente.AcessoPacienteService;
import br.com.controlemedicamentos.paciente.Paciente;
import br.com.controlemedicamentos.posologia.Posologia;
import br.com.controlemedicamentos.posologia.PosologiaRepository;
import br.com.controlemedicamentos.usuario.UsuarioRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class MedicamentoService {

    private final MedicamentoRepository medicamentos;
    private final EstoqueRepository estoques;
    private final MovimentacaoEstoqueRepository movimentacoes;
    private final PosologiaRepository posologias;
    private final DoseRepository doses;
    private final UsuarioRepository usuarios;
    private final AcessoPacienteService acessoPaciente;
    private final AcessoMedicamento acesso;
    private final ConsultaEstoque consultaEstoque;
    private final Clock relogio;

    private final HistoricoService historico;

    public MedicamentoService(MedicamentoRepository medicamentos, EstoqueRepository estoques,
                              MovimentacaoEstoqueRepository movimentacoes, PosologiaRepository posologias,
                              DoseRepository doses, UsuarioRepository usuarios,
                              AcessoPacienteService acessoPaciente, AcessoMedicamento acesso,
                              ConsultaEstoque consultaEstoque, HistoricoService historico, Clock relogio) {
        this.historico = historico;
        this.medicamentos = medicamentos;
        this.estoques = estoques;
        this.movimentacoes = movimentacoes;
        this.posologias = posologias;
        this.doses = doses;
        this.usuarios = usuarios;
        this.acessoPaciente = acessoPaciente;
        this.acesso = acesso;
        this.consultaEstoque = consultaEstoque;
        this.relogio = relogio;
    }

    /** Cadastra o remédio já com o estoque (zerado, ou com o estoque inicial informado). */
    @Transactional
    public MedicamentoResponse criar(UUID usuarioId, UUID pacienteId, MedicamentoRequest req) {
        Paciente paciente = acessoPaciente.exigirEdicao(usuarioId, pacienteId).getPaciente();

        Medicamento med = new Medicamento(paciente, req.nome(), req.unidade());
        med.alterarDetalhes(req.principioAtivo(), req.concentracao(), req.formaFarmaceutica(),
                req.instrucoes(), null);
        medicamentos.save(med);
        evento(med, TipoEvento.REMEDIO_CADASTRADO, usuarioId);

        Estoque estoque = estoques.save(new Estoque(med));
        if (req.estoqueInicial() != null && req.estoqueInicial().signum() > 0) {
            movimentacoes.save(MovimentacaoEstoque.entrada(estoque, req.estoqueInicial(),
                    usuarios.getReferenceById(usuarioId), "Estoque inicial"));
        }
        return resposta(med);
    }

    /** Os ativos; com {@code incluirInativos}, os desativados vêm no fim da lista. */
    @Transactional(readOnly = true)
    public List<MedicamentoResponse> listar(UUID usuarioId, UUID pacienteId, boolean incluirInativos) {
        acessoPaciente.exigirAcesso(usuarioId, pacienteId);
        List<Medicamento> lista = new ArrayList<>(medicamentos.findByPacienteIdAndAtivoTrueOrderByNome(pacienteId));
        if (incluirInativos) {
            lista.addAll(medicamentos.findByPacienteIdAndAtivoFalseOrderByNome(pacienteId));
        }
        return lista.stream().map(this::resposta).toList();
    }

    @Transactional(readOnly = true)
    public MedicamentoResponse buscar(UUID usuarioId, UUID medicamentoId) {
        return resposta(acesso.exigirAcesso(usuarioId, medicamentoId));
    }

    /**
     * Parou de tomar este remédio. Ele some da lista (o histórico fica), as receitas
     * dele são encerradas e as doses futuras ainda não registradas são apagadas.
     */
    @Transactional
    public MedicamentoResponse desativar(UUID usuarioId, UUID medicamentoId) {
        Medicamento med = acesso.exigirEdicao(usuarioId, medicamentoId);
        if (!med.isAtivo()) {
            throw new RegraNegocioException("Este medicamento já foi desativado");
        }
        med.desativar();
        evento(med, TipoEvento.REMEDIO_PARADO, usuarioId);
        for (Posologia p : posologias.findByMedicamentoIdAndAtivaTrue(medicamentoId)) {
            p.encerrar();
            doses.excluirPendentesFuturas(p.getId(), relogio.instant());
        }
        return resposta(medicamentos.findById(medicamentoId).orElseThrow());
    }

    @Transactional
    public MedicamentoResponse editar(UUID usuarioId, UUID medicamentoId, MedicamentoEdicaoRequest req) {
        Medicamento med = acesso.exigirEdicao(usuarioId, medicamentoId);
        med.editar(req.nome(), req.unidade(), req.principioAtivo(), req.concentracao(),
                req.formaFarmaceutica(), req.instrucoes());
        evento(med, TipoEvento.REMEDIO_EDITADO, usuarioId);
        return resposta(med);
    }

    @Transactional
    public MedicamentoResponse reativar(UUID usuarioId, UUID medicamentoId) {
        Medicamento med = acesso.exigirEdicao(usuarioId, medicamentoId);
        if (med.isAtivo()) {
            throw new RegraNegocioException("Este medicamento já está em uso");
        }
        med.reativar();
        evento(med, TipoEvento.REMEDIO_REATIVADO, usuarioId);
        return resposta(med);
    }

    private void evento(Medicamento med, TipoEvento tipo, UUID usuarioId) {
        historico.registrar(med.getPaciente(), tipo, usuarioId, DetalheEvento.remedio(med), relogio.instant());
    }

    MedicamentoResponse resposta(Medicamento med) {
        Estoque estoque = estoques.findById(med.getId()).orElse(null);
        Long dias = med.isAtivo() ? consultaEstoque.diasRestantes(med).orElse(null) : null;
        return MedicamentoResponse.de(med, estoque, dias);
    }
}
