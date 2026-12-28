package br.com.controlemedicamentos.paciente;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VinculoCuidadoRepository extends JpaRepository<VinculoCuidado, UUID> {

    /** Usado na checagem de autorização de toda operação sobre um paciente. */
    Optional<VinculoCuidado> findByUsuarioIdAndPacienteIdAndStatus(UUID usuarioId, UUID pacienteId, StatusVinculo status);

    /** Quem deve receber alertas de dose perdida / estoque baixo. */
    List<VinculoCuidado> findByPacienteIdAndStatusAndRecebeAlertasTrue(UUID pacienteId, StatusVinculo status);

    /** Quem cuida das doses no dia a dia: recebe os lembretes de horário. */
    List<VinculoCuidado> findByPacienteIdAndStatusAndPodeRegistrarDoseTrue(UUID pacienteId, StatusVinculo status);

    List<VinculoCuidado> findByUsuarioIdOrderByCriadoEm(UUID usuarioId);

    /** Qualquer status: a tabela só permite um vínculo por pessoa e paciente. */
    Optional<VinculoCuidado> findByUsuarioIdAndPacienteId(UUID usuarioId, UUID pacienteId);

    /** Quem cuida do paciente (ou foi convidado), com o usuário já carregado. */
    @Query("""
            select v from VinculoCuidado v
              left join fetch v.usuario
            where v.paciente.id = :pacienteId and v.status in :status
            order by v.criadoEm
            """)
    List<VinculoCuidado> findDoPaciente(@Param("pacienteId") UUID pacienteId,
                                        @Param("status") Collection<StatusVinculo> status);

    /** Convites guardados pelo e-mail, de quem ainda não tinha conta. */
    @Query("""
            select v from VinculoCuidado v
            where v.usuario is null and v.emailConvidado = :email and v.status = 'PENDENTE'
            """)
    List<VinculoCuidado> findPendentesSemConta(@Param("email") String email);

    boolean existsByPacienteIdAndPapelAndStatusIn(UUID pacienteId, PapelVinculo papel,
                                                  java.util.Collection<StatusVinculo> status);

    boolean existsByPacienteIdAndEmailConvidadoAndStatus(UUID pacienteId, String email, StatusVinculo status);

    /** Convites recebidos, com o paciente já carregado. */
    @Query("""
            select v from VinculoCuidado v
              join fetch v.paciente
            where v.usuario.id = :usuarioId and v.status = :status
            order by v.criadoEm
            """)
    List<VinculoCuidado> findDoUsuario(@Param("usuarioId") UUID usuarioId, @Param("status") StatusVinculo status);
}
