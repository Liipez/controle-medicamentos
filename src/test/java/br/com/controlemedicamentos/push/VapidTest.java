package br.com.controlemedicamentos.push;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.Signature;
import java.time.Instant;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class VapidTest {

    @Test
    void cabecalhoTemTokenAssinadoParaOServicoDePush() throws Exception {
        KeyPair par = ChavesEc.novoPar();
        String publica = Base64.getUrlEncoder().withoutPadding().encodeToString(ChavesEc.bytes(par.getPublic()));
        Vapid vapid = new Vapid(publica, Base64.getUrlEncoder().withoutPadding()
                .encodeToString(ChavesEc.bytesPrivada(par.getPrivate())), "mailto:avisos@exemplo.com");

        String cabecalho = vapid.cabecalho("https://fcm.googleapis.com/fcm/send/abc123", Instant.parse("2026-12-28T10:00:00Z"));

        assertThat(cabecalho).startsWith("vapid t=").endsWith(", k=" + publica);
        String jwt = cabecalho.substring("vapid t=".length(), cabecalho.indexOf(", k="));
        String[] partes = jwt.split("\\.");
        String claims = new String(Base64.getUrlDecoder().decode(partes[1]), StandardCharsets.UTF_8);
        assertThat((String) JsonPath.read(claims, "$.aud")).isEqualTo("https://fcm.googleapis.com");
        assertThat((String) JsonPath.read(claims, "$.sub")).isEqualTo("mailto:avisos@exemplo.com");
        assertThat(((Number) JsonPath.read(claims, "$.exp")).longValue())
                .isEqualTo(Instant.parse("2026-12-28T22:00:00Z").getEpochSecond());

        Signature ecdsa = Signature.getInstance("SHA256withECDSAinP1363Format");
        ecdsa.initVerify(par.getPublic());
        ecdsa.update((partes[0] + "." + partes[1]).getBytes(StandardCharsets.US_ASCII));
        assertThat(ecdsa.verify(Base64.getUrlDecoder().decode(partes[2]))).isTrue();
    }
}
