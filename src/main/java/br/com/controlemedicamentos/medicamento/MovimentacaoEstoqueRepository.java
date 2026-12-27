package br.com.controlemedicamentos.medicamento;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MovimentacaoEstoqueRepository extends JpaRepository<MovimentacaoEstoque, UUID> {

    List<MovimentacaoEstoque> findByEstoqueMedicamentoIdOrderByCriadoEmDesc(UUID medicamentoId);

    boolean existsByDoseIdAndTipo(UUID doseId, TipoMovimentacao tipo);

    long countByDoseIdAndTipo(UUID doseId, TipoMovimentacao tipo);

    /** A dose deu baixa no estoque e ainda não foi desfeita (baixas maiores que estornos). */
    default boolean temBaixaAtiva(UUID doseId) {
        return countByDoseIdAndTipo(doseId, TipoMovimentacao.BAIXA_DOSE)
                > countByDoseIdAndTipo(doseId, TipoMovimentacao.ESTORNO_DOSE);
    }

    List<MovimentacaoEstoque> findTop20ByEstoqueMedicamentoIdOrderByCriadoEmDesc(UUID medicamentoId);
}
