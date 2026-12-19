package br.com.controlemedicamentos.medicamento;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MedicamentoRepository extends JpaRepository<Medicamento, UUID> {

    List<Medicamento> findByPacienteIdAndAtivoTrueOrderByNome(UUID pacienteId);

    /** Todos, inclusive os desativados (exportação de dados). */
    List<Medicamento> findByPacienteIdOrderByNome(UUID pacienteId);

    List<Medicamento> findByPacienteIdAndAtivoFalseOrderByNome(UUID pacienteId);
}
