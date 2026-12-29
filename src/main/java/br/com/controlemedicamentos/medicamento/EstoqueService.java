package br.com.controlemedicamentos.medicamento;

import br.com.controlemedicamentos.compartilhado.RegraNegocioException;
import br.com.controlemedicamentos.historico.DetalheEvento;
import br.com.controlemedicamentos.historico.HistoricoService;
import br.com.controlemedicamentos.historico.TipoEvento;
import br.com.controlemedicamentos.notificacao.ConsultaEstoque;
import br.com.controlemedicamentos.usuario.Usuario;
import br.com.controlemedicamentos.usuario.UsuarioRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.UUID;

/**
 * O saldo só muda por {@link MovimentacaoEstoque}: cada entrada, baixa ou ajuste fica no
 * histórico com quem fez e quando. Por isso {@code Estoque.aplicar(...)} não é público.
 */
@Service
public class EstoqueService {

    private final EstoqueRepository estoques;
    private final MovimentacaoEstoqueRepository movimentacoes;
    private final UsuarioRepository usuarios;
    private final AcessoMedicamento acesso;
    private final ConsultaEstoque consultaEstoque;

    private final HistoricoService historico;
    private final Clock relogio;

    public EstoqueService(EstoqueRepository estoques, MovimentacaoEstoqueRepository movimentacoes,
                          UsuarioRepository usuarios, AcessoMedicamento acesso, ConsultaEstoque consultaEstoque,
                          HistoricoService historico, Clock relogio) {
        this.historico = historico;
        this.relogio = relogio;
        this.estoques = estoques;
        this.movimentacoes = movimentacoes;
        this.usuarios = usuarios;
        this.acesso = acesso;
        this.consultaEstoque = consultaEstoque;
    }

    @Transactional(readOnly = true)
    public EstoqueResponse ver(UUID usuarioId, UUID medicamentoId) {
        Medicamento med = acesso.exigirAcesso(usuarioId, medicamentoId);
        return resposta(med, estoques.findById(medicamentoId).orElse(null));
    }

    @Transactional
    public EstoqueResponse entrada(UUID usuarioId, UUID medicamentoId, EntradaEstoqueRequest req) {
        Medicamento med = editavelEAtivo(usuarioId, medicamentoId);
        Estoque estoque = estoqueDe(med);
        movimentacoes.save(MovimentacaoEstoque.entrada(estoque, req.quantidade(), usuario(usuarioId), req.observacao()));
        historico.registrar(med.getPaciente(), TipoEvento.ESTOQUE_ENTRADA, usuario(usuarioId),
                DetalheEvento.estoque(med, req.quantidade()), relogio.instant());
        return resposta(med, estoque);
    }

    @Transactional
    public EstoqueResponse ajuste(UUID usuarioId, UUID medicamentoId, AjusteEstoqueRequest req) {
        Medicamento med = editavelEAtivo(usuarioId, medicamentoId);
        Estoque estoque = estoqueDe(med);
        // Se o ajuste deixaria o saldo negativo, Estoque.aplicar recusa (422)
        movimentacoes.save(MovimentacaoEstoque.ajuste(estoque, req.quantidade(), usuario(usuarioId), req.motivo()));
        historico.registrar(med.getPaciente(), TipoEvento.ESTOQUE_AJUSTE, usuario(usuarioId),
                DetalheEvento.estoque(med, estoque.getQuantidade()), relogio.instant());
        return resposta(med, estoque);
    }

    @Transactional
    public EstoqueResponse alterarAviso(UUID usuarioId, UUID medicamentoId, AvisoEstoqueRequest req) {
        Medicamento med = acesso.exigirEdicao(usuarioId, medicamentoId);
        Estoque estoque = estoqueDe(med);
        estoque.alterarDiasParaAviso(req.diasParaAviso());
        return resposta(med, estoque);
    }

    private Medicamento editavelEAtivo(UUID usuarioId, UUID medicamentoId) {
        Medicamento med = acesso.exigirEdicao(usuarioId, medicamentoId);
        if (!med.isAtivo()) {
            throw new RegraNegocioException("Este medicamento foi desativado");
        }
        return med;
    }

    /** Medicamentos cadastrados por esta API já nascem com estoque; os antigos ganham um aqui. */
    private Estoque estoqueDe(Medicamento med) {
        return estoques.findById(med.getId()).orElseGet(() -> estoques.save(new Estoque(med)));
    }

    private Usuario usuario(UUID usuarioId) {
        return usuarios.getReferenceById(usuarioId);
    }

    private EstoqueResponse resposta(Medicamento med, Estoque estoque) {
        estoques.flush();   // grava o saldo antes de ler o histórico
        Long dias = med.isAtivo() ? consultaEstoque.diasRestantes(med).orElse(null) : null;
        MedicamentoResponse m = MedicamentoResponse.de(med, estoque, dias);
        var historico = movimentacoes.findTop20ByEstoqueMedicamentoIdOrderByCriadoEmDesc(med.getId()).stream()
                .map(EstoqueResponse.Movimentacao::de)
                .toList();
        return new EstoqueResponse(med.getId(), med.getNome(), med.getUnidade(), m.estoque(),
                estoque == null ? 5 : estoque.getDiasParaAviso(), dias, m.estoqueBaixo(), historico);
    }
}
