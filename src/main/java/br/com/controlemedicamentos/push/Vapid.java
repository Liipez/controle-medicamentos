package br.com.controlemedicamentos.push;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.Signature;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

/**
 * Identifica o nosso servidor para o serviço de push (VAPID, RFC 8292): um token curto
 * assinado com a chave privada, que prova que fomos nós que pedimos a inscrição.
 */
final class Vapid {

    private static final Duration VALIDADE = Duration.ofHours(12);
    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();

    private final String chavePublica;
    private final PrivateKey chavePrivada;
    private final String assunto;

    Vapid(String chavePublica, String chavePrivada, String assunto) {
        ChavesEc.publica(Base64.getUrlDecoder().decode(chavePublica)); // valida já na subida
        this.chavePublica = chavePublica;
        this.chavePrivada = ChavesEc.privada(Base64.getUrlDecoder().decode(chavePrivada));
        this.assunto = assunto;
    }

    String chavePublica() {
        return chavePublica;
    }

    /** O valor do cabeçalho Authorization para um envio a este endpoint. */
    String cabecalho(String endpoint, Instant agora) {
        URI uri = URI.create(endpoint);
        String audiencia = uri.getScheme() + "://" + uri.getAuthority();
        String cabecalhoJwt = B64.encodeToString("{\"typ\":\"JWT\",\"alg\":\"ES256\"}".getBytes(StandardCharsets.UTF_8));
        String claims = B64.encodeToString(("{\"aud\":\"" + audiencia + "\",\"exp\":"
                + agora.plus(VALIDADE).getEpochSecond() + ",\"sub\":\"" + assunto + "\"}")
                .getBytes(StandardCharsets.UTF_8));
        String assinado = cabecalhoJwt + "." + claims;
        try {
            Signature ecdsa = Signature.getInstance("SHA256withECDSAinP1363Format");
            ecdsa.initSign(chavePrivada);
            ecdsa.update(assinado.getBytes(StandardCharsets.US_ASCII));
            return "vapid t=" + assinado + "." + B64.encodeToString(ecdsa.sign()) + ", k=" + chavePublica;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Não foi possível assinar o token VAPID", e);
        }
    }
}
