package br.com.controlemedicamentos.compartilhado;

import org.springframework.security.oauth2.jwt.Jwt;

import java.util.UUID;

/** Extrai o ID do usuário do token (claim "sub"). */
public final class UsuarioLogado {

    private UsuarioLogado() {
    }

    public static UUID id(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
