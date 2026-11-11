package br.com.controlemedicamentos.paciente;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface PacienteRepository extends JpaRepository<Paciente, UUID> {

    /** Pacientes que o usuário pode ver: só via vínculo ATIVO. */
    @Query("""
            select v.paciente from VinculoCuidado v
            where v.usuario.id = :usuarioId
              and v.status = br.com.controlemedicamentos.paciente.StatusVinculo.ATIVO
            order by v.paciente.nome
            """)
    List<Paciente> findVisiveisPor(@Param("usuarioId") UUID usuarioId);
}
