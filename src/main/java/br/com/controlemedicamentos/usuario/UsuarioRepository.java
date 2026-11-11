package br.com.controlemedicamentos.usuario;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {

    /** O e-mail é gravado normalizado; normalize o parâmetro com {@link Usuario#normalizarEmail}. */
    Optional<Usuario> findByEmail(String email);

    boolean existsByEmail(String email);
}
