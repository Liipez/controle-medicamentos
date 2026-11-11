package br.com.controlemedicamentos.auth;

import br.com.controlemedicamentos.usuario.Usuario;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Emite o JWT. O token só carrega o ID do usuário (sub), nada de dado pessoal:
 * o conteúdo de um JWT é legível por qualquer um, só a assinatura é protegida.
 */
@Service
public class TokenService {

    public static final String EMISSOR = "controle-medicamentos";

    private final JwtEncoder encoder;
    private final Clock relogio;
    private final Duration validade;

    public TokenService(JwtEncoder encoder, Clock relogio,
                        @Value("${app.seguranca.jwt-validade:PT8H}") Duration validade) {
        this.encoder = encoder;
        this.relogio = relogio;
        this.validade = validade;
    }

    public TokenResponse gerar(Usuario usuario) {
        Instant agora = relogio.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(EMISSOR)
                .subject(usuario.getId().toString())
                .issuedAt(agora)
                .expiresAt(agora.plus(validade))
                .build();
        String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        return TokenResponse.bearer(token, validade.toSeconds());
    }
}
