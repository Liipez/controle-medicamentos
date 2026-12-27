package br.com.controlemedicamentos.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RedefinicaoSenhaRepository extends JpaRepository<RedefinicaoSenha, UUID> {

    Optional<RedefinicaoSenha> findByTokenHash(String tokenHash);

    /** Já pediu há pouco? (limite de um e-mail por minuto por conta) */
    boolean existsByUsuarioIdAndCriadoEmAfter(UUID usuarioId, Instant desde);

    /** Um pedido novo cancela os anteriores ainda abertos: só o último link vale. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update RedefinicaoSenha r set r.usadoEm = :agora where r.usuario.id = :usuarioId and r.usadoEm is null")
    int cancelarAbertos(@Param("usuarioId") UUID usuarioId, @Param("agora") Instant agora);
}
