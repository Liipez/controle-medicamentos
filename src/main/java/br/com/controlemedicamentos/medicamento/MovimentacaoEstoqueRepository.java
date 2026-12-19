package br.com.controlemedicamentos.medicamento;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MovimentacaoEstoqueRepository extends JpaRepository<MovimentacaoEstoque, UUID> {

    List<MovimentacaoEstoque> findByEstoqueMedicamentoIdOrderByCriadoEmDesc(UUID medicamentoId);

    boolean existsByDoseIdAndTipo(UUID doseId, TipoMovimentacao tipo);

    List<MovimentacaoEstoque> findTop20ByEstoqueMedicamentoIdOrderByCriadoEmDesc(UUID medicamentoId);
}
