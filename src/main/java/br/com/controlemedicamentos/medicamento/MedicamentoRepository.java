package br.com.controlemedicamentos.medicamento;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MedicamentoRepository extends JpaRepository<Medicamento, UUID> {

    List<Medicamento> findByPacienteIdAndAtivoTrueOrderByNome(UUID pacienteId);

    /** Todos, inclusive os desativados (exportação de dados). */
    List<Medicamento> findByPacienteIdOrderByNome(UUID pacienteId);

    List<Medicamento> findByPacienteIdAndAtivoFalseOrderByNome(UUID pacienteId);

    /** Quando o primeiro remédio do paciente foi cadastrado (o calendário não volta antes disso). */
    @Query("select min(m.criadoEm) from Medicamento m where m.paciente.id = :pacienteId")
    Optional<Instant> primeiroCadastro(@Param("pacienteId") UUID pacienteId);
}
