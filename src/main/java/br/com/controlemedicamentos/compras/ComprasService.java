package br.com.controlemedicamentos.compras;

import br.com.controlemedicamentos.medicamento.Estoque;
import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.medicamento.MedicamentoRepository;
import br.com.controlemedicamentos.notificacao.ConsultaEstoque;
import br.com.controlemedicamentos.paciente.StatusVinculo;
import br.com.controlemedicamentos.paciente.VinculoCuidado;
import br.com.controlemedicamentos.paciente.VinculoCuidadoRepository;
import br.com.controlemedicamentos.posologia.ConsumoDiario;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** A lista de compras de todos os pacientes de quem pede. */
@Service
public class ComprasService {

    /** Entra o que acaba em até tantos dias (ou o que já está com o selo "Acabando"). */
    static final int DIAS_DA_LISTA = 7;
    /** Quanto comprar: o que cobre tantos dias de uso. */
    static final int DIAS_PARA_COMPRAR = 30;

    private final VinculoCuidadoRepository vinculos;
    private final MedicamentoRepository medicamentos;
    private final ConsultaEstoque consultaEstoque;

    public ComprasService(VinculoCuidadoRepository vinculos, MedicamentoRepository medicamentos,
                          ConsultaEstoque consultaEstoque) {
        this.vinculos = vinculos;
        this.medicamentos = medicamentos;
        this.consultaEstoque = consultaEstoque;
    }

    @Transactional(readOnly = true)
    public List<ComprasResponse> listar(UUID usuarioId) {
        List<ComprasResponse> lista = new ArrayList<>();
        List<VinculoCuidado> meus = vinculos.findDoUsuario(usuarioId, StatusVinculo.ATIVO).stream()
                .sorted(Comparator.comparing(v -> v.getPaciente().getNome().toLowerCase()))
                .toList();
        for (VinculoCuidado v : meus) {
            List<ComprasResponse.Item> itens = medicamentos
                    .findByPacienteIdAndAtivoTrueOrderByNome(v.getPaciente().getId()).stream()
                    .map(m -> item(m, v.isPodeEditar()))
                    .flatMap(Optional::stream)
                    .sorted(Comparator.comparingLong(ComprasResponse.Item::diasRestantes)
                            .thenComparing(ComprasResponse.Item::nome))
                    .toList();
            if (!itens.isEmpty()) {
                lista.add(new ComprasResponse(v.getPaciente().getId(), v.getPaciente().getNome(), itens));
            }
        }
        return lista;
    }

    private Optional<ComprasResponse.Item> item(Medicamento m, boolean podeEditar) {
        Estoque estoque = consultaEstoque.estoqueDe(m);
        if (estoque == null) {
            return Optional.empty();
        }
        ConsumoDiario consumo = consultaEstoque.consumo(m);
        BigDecimal saldo = estoque.getQuantidade();
        Optional<Long> dias = consumo.diasRestantes(saldo);
        // Sem receita em uso não há consumo: não dá para dizer quando acaba.
        if (dias.isEmpty() || (dias.get() > DIAS_DA_LISTA && dias.get() > estoque.getDiasParaAviso())) {
            return Optional.empty();
        }
        BigDecimal comprar = consumo.porDia().multiply(BigDecimal.valueOf(DIAS_PARA_COMPRAR)).subtract(saldo)
                .max(BigDecimal.ZERO).setScale(0, RoundingMode.CEILING);
        String nome = m.getConcentracao() == null || m.getConcentracao().isBlank()
                ? m.getNome() : m.getNome() + " " + m.getConcentracao();
        return Optional.of(new ComprasResponse.Item(m.getId(), nome, m.getUnidade(), saldo, dias.get(), comprar, podeEditar));
    }
}
