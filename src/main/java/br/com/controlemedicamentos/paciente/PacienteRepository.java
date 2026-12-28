package br.com.controlemedicamentos.paciente;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface PacienteRepository extends JpaRepository<Paciente, UUID> {

    /** Se a conta já é o próprio paciente de algum paciente (no máximo um). */
    boolean existsByUsuarioId(UUID usuarioId);

    /** Pacientes que o usuário pode ver: só via vínculo ATIVO. */
    @Query("""
            select v.paciente from VinculoCuidado v
            where v.usuario.id = :usuarioId
              and v.status = br.com.controlemedicamentos.paciente.StatusVinculo.ATIVO
            order by v.paciente.nome
            """)
    List<Paciente> findVisiveisPor(@Param("usuarioId") UUID usuarioId);

    /** IDs dos pacientes de quem o usuário é o RESPONSÁVEL ativo. */
    @Query("""
            select v.paciente.id from VinculoCuidado v
            where v.usuario.id = :usuarioId
              and v.papel = br.com.controlemedicamentos.paciente.PapelVinculo.RESPONSAVEL
              and v.status = br.com.controlemedicamentos.paciente.StatusVinculo.ATIVO
            """)
    List<UUID> findIdsSobResponsabilidadeDe(@Param("usuarioId") UUID usuarioId);

    /**
     * Apaga os pacientes direto no banco. Os ON DELETE CASCADE das migrations levam junto
     * medicamentos, estoque, posologias, doses, vínculos e avisos.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = "DELETE FROM paciente WHERE id IN (:ids)")
    int excluirComTudo(@Param("ids") Collection<UUID> ids);
}
