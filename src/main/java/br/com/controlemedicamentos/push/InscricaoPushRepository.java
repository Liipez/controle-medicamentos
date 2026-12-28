package br.com.controlemedicamentos.push;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InscricaoPushRepository extends JpaRepository<InscricaoPush, UUID> {

    Optional<InscricaoPush> findByEndpoint(String endpoint);

    List<InscricaoPush> findByUsuarioId(UUID usuarioId);

    boolean existsByUsuarioId(UUID usuarioId);
}
