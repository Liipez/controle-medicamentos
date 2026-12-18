package br.com.controlemedicamentos.medicamento;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface EstoqueRepository extends JpaRepository<Estoque, UUID> {

    /** Estoques de medicamentos em uso, já com medicamento e paciente carregados. */
    @Query("""
            select e from Estoque e
              join fetch e.medicamento m
              join fetch m.paciente
            where m.ativo = true
            """)
    List<Estoque> findDeMedicamentosAtivos();
}
