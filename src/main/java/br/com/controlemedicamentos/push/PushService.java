package br.com.controlemedicamentos.push;

import br.com.controlemedicamentos.compartilhado.RecursoNaoEncontradoException;
import br.com.controlemedicamentos.compartilhado.RegraNegocioException;
import br.com.controlemedicamentos.usuario.UsuarioRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.Clock;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

/** Guarda e apaga os aparelhos inscritos. Com o push desligado, não guarda nada. */
@Service
public class PushService {

    /**
     * Só aceitamos endereços dos serviços de push dos navegadores: o servidor faz POST no endereço
     * recebido, e sem esta lista alguém poderia fazê-lo chamar qualquer endereço (inclusive internos).
     */
    private static final List<String> SERVICOS_DE_PUSH = List.of(
            "fcm.googleapis.com",            // Chrome, Edge, Android
            "push.services.mozilla.com",     // Firefox
            "push.apple.com",                // Safari, iPhone
            "notify.windows.com");           // Edge antigo no Windows

    private final InscricaoPushRepository inscricoes;
    private final UsuarioRepository usuarios;
    private final ObjectProvider<Vapid> vapid;
    private final Clock relogio;

    public PushService(InscricaoPushRepository inscricoes, UsuarioRepository usuarios,
                       ObjectProvider<Vapid> vapid, Clock relogio) {
        this.inscricoes = inscricoes;
        this.usuarios = usuarios;
        this.vapid = vapid;
        this.relogio = relogio;
    }

    public String chavePublica() {
        Vapid v = vapid.getIfAvailable();
        if (v == null) {
            throw new RecursoNaoEncontradoException("Avisos no celular não estão ligados");
        }
        return v.chavePublica();
    }

    @Transactional
    public void inscrever(UUID usuarioId, InscricaoRequest req) {
        if (vapid.getIfAvailable() == null) {
            return;
        }
        validar(req);
        var usuario = usuarios.getReferenceById(usuarioId);
        inscricoes.findByEndpoint(req.endpoint()).ifPresentOrElse(
                existente -> existente.renovar(usuario, req.keys().p256dh(), req.keys().auth()),
                () -> inscricoes.save(new InscricaoPush(usuario, req.endpoint(), req.keys().p256dh(),
                        req.keys().auth(), relogio.instant())));
    }

    @Transactional
    public void desinscrever(UUID usuarioId, String endpoint) {
        inscricoes.findByEndpoint(endpoint)
                .filter(i -> i.getUsuario().getId().equals(usuarioId))
                .ifPresent(inscricoes::delete);
    }

    private static void validar(InscricaoRequest req) {
        URI uri;
        try {
            uri = URI.create(req.endpoint());
        } catch (IllegalArgumentException e) {
            throw new RegraNegocioException("Este endereço de aviso não é de um serviço de push conhecido");
        }
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase();
        boolean conhecido = SERVICOS_DE_PUSH.stream().anyMatch(s -> host.equals(s) || host.endsWith("." + s));
        if (!"https".equals(uri.getScheme()) || !conhecido) {
            throw new RegraNegocioException("Este endereço de aviso não é de um serviço de push conhecido");
        }
        try {
            ChavesEc.publica(Base64.getUrlDecoder().decode(req.keys().p256dh()));
            if (Base64.getUrlDecoder().decode(req.keys().auth()).length != 16) {
                throw new IllegalArgumentException("auth");
            }
        } catch (IllegalArgumentException e) {
            throw new RegraNegocioException("As chaves deste aparelho não são válidas");
        }
    }
}
