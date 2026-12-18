package br.com.controlemedicamentos.usuario;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ConsentimentoRepository extends JpaRepository<Consentimento, UUID> {

    List<Consentimento> findByUsuarioIdAndRevogadoEmIsNull(UUID usuarioId);

    List<Consentimento> findByUsuarioIdOrderByAceitoEm(UUID usuarioId);
}
