package br.com.controlemedicamentos.usuario;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {

    /** O e-mail é gravado normalizado; normalize o parâmetro com {@link Usuario#normalizarEmail}. */
    Optional<Usuario> findByEmail(String email);

    boolean existsByEmail(String email);

    /** Apaga direto no banco: consentimentos, vínculos e avisos vão junto (ON DELETE CASCADE). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = "DELETE FROM usuario WHERE id = :id")
    int excluir(@Param("id") UUID id);
}
