package br.com.controlemedicamentos.auth;

/** Resposta de cadastro e login: o token que vai no header Authorization: Bearer ... */
public record TokenResponse(String accessToken, String tokenType, long expiresIn) {

    public static TokenResponse bearer(String token, long expiraEmSegundos) {
        return new TokenResponse(token, "Bearer", expiraEmSegundos);
    }
}
