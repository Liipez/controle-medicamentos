package br.com.controlemedicamentos.paciente;

import org.springframework.data.jpa.repository.JpaRepository;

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
}
