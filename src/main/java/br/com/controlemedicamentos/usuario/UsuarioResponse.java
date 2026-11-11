package br.com.controlemedicamentos.usuario;

import java.util.UUID;

/** O que a API mostra de um usuário. Nunca inclui o hash da senha. */
public record UsuarioResponse(UUID id, String nome, String email, String fusoHorario) {

    public static UsuarioResponse de(Usuario u) {
        return new UsuarioResponse(u.getId(), u.getNome(), u.getEmail(), u.getFusoHorario().getId());
    }
}
