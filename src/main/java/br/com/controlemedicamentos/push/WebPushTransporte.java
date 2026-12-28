package br.com.controlemedicamentos.push;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;

/** Envia de verdade: cifra a mensagem (RFC 8291), assina com VAPID (RFC 8292) e faz o POST. */
@Component
@ConditionalOnProperty(name = "app.notificacoes.push.habilitado", havingValue = "true")
public class WebPushTransporte implements TransportePush {

    /** Quanto tempo o serviço de push guarda o aviso se o celular estiver desligado. */
    private static final Duration GUARDAR_POR = Duration.ofHours(1);

    private final Vapid vapid;
    private final Clock relogio;
    // Respeita o proxy da JVM, se houver (https.proxyHost); sem ele, vai direto.
    private final HttpClient http = HttpClient.newBuilder()
            .proxy(ProxySelector.getDefault())
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public WebPushTransporte(Vapid vapid, Clock relogio) {
        this.vapid = vapid;
        this.relogio = relogio;
    }

    @Override
    public int enviar(InscricaoPush inscricao, String payload) {
        Base64.Decoder b64 = Base64.getUrlDecoder();
        byte[] corpo = CriptografiaPush.cifrar(payload.getBytes(StandardCharsets.UTF_8),
                b64.decode(inscricao.getP256dh()), b64.decode(inscricao.getAuth()));
        HttpRequest pedido = HttpRequest.newBuilder(URI.create(inscricao.getEndpoint()))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", vapid.cabecalho(inscricao.getEndpoint(), relogio.instant()))
                .header("Content-Encoding", "aes128gcm")
                .header("Content-Type", "application/octet-stream")
                .header("TTL", String.valueOf(GUARDAR_POR.toSeconds()))
                .header("Urgency", "high")
                .POST(HttpRequest.BodyPublishers.ofByteArray(corpo))
                .build();
        try {
            return http.send(pedido, HttpResponse.BodyHandlers.discarding()).statusCode();
        } catch (IOException e) {
            throw new UncheckedIOException("Serviço de push não respondeu", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Envio interrompido", e);
        }
    }
}
