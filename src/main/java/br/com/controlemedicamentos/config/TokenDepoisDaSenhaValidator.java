package br.com.controlemedicamentos.config;

import br.com.controlemedicamentos.usuario.UsuarioRepository;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * Recusa o token emitido antes da última troca de senha. Assim, trocar a senha
 * desconecta os outros aparelhos (ex.: um celular perdido que ficou logado).
 *
 * <p>O "iat" do token tem precisão de segundos; por isso a comparação é com o
 * horário da troca truncado para segundos (o token novo, do mesmo segundo, vale).
 */
public class TokenDepoisDaSenhaValidator implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2Error SENHA_TROCADA =
            new OAuth2Error("invalid_token", "A senha foi trocada depois que este token foi emitido", null);

    private final UsuarioRepository usuarios;

    public TokenDepoisDaSenhaValidator(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        Instant emitido = jwt.getIssuedAt();
        UUID id;
        try {
            id = UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException | NullPointerException e) {
            return OAuth2TokenValidatorResult.failure(SENHA_TROCADA);
        }
        Instant trocada = usuarios.findById(id).map(u -> u.getSenhaAlteradaEm()).orElse(null);
        if (trocada != null && (emitido == null || emitido.isBefore(trocada.truncatedTo(ChronoUnit.SECONDS)))) {
            return OAuth2TokenValidatorResult.failure(SENHA_TROCADA);
        }
        return OAuth2TokenValidatorResult.success();
    }
}
