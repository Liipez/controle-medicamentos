package br.com.controlemedicamentos.historico;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface EventoPacienteRepository extends JpaRepository<EventoPaciente, UUID> {

    @Query(value = """
            SELECT * FROM evento_paciente WHERE paciente_id = :paciente
            ORDER BY quando DESC, id DESC LIMIT :limite""", nativeQuery = true)
    List<EventoPaciente> maisRecentes(@Param("paciente") UUID pacienteId, @Param("limite") int limite);

    /** Os eventos que vêm depois de {@code cursor} na mesma ordem (mais antigos). Vazio se o cursor não é deste paciente. */
    @Query(value = """
            SELECT e.* FROM evento_paciente e
            JOIN evento_paciente c ON c.id = :cursor AND c.paciente_id = :paciente
            WHERE e.paciente_id = :paciente AND (e.quando, e.id) < (c.quando, c.id)
            ORDER BY e.quando DESC, e.id DESC LIMIT :limite""", nativeQuery = true)
    List<EventoPaciente> antesDe(@Param("paciente") UUID pacienteId, @Param("cursor") UUID cursor,
                                 @Param("limite") int limite);
}
