package br.com.controlemedicamentos.auth;

import br.com.controlemedicamentos.compartilhado.RegraNegocioException;
import br.com.controlemedicamentos.notificacao.CanalNotificacao;
import br.com.controlemedicamentos.notificacao.EnviadorNotificacao;
import br.com.controlemedicamentos.usuario.Usuario;
import br.com.controlemedicamentos.usuario.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

/**
 * Esqueci minha senha. A resposta é sempre a mesma, com ou sem conta: assim ninguém
 * descobre quais e-mails estão cadastrados. O link vale 1 hora e uma vez só.
 */
@Service
public class RecuperacaoSenhaService {

    private static final Logger log = LoggerFactory.getLogger(RecuperacaoSenhaService.class);
    static final Duration VALIDADE = Duration.ofHours(1);
    /** Um e-mail por minuto por conta: sem isso, dá para encher a caixa da pessoa e gastar a cota do app. */
    static final Duration INTERVALO_MINIMO = Duration.ofMinutes(1);
    private static final String LINK_INVALIDO = "Este link não vale mais. Peça outro.";

    private final UsuarioRepository usuarios;
    private final RedefinicaoSenhaRepository pedidos;
    private final PasswordEncoder senhas;
    private final Optional<EnviadorNotificacao> email;
    private final Clock relogio;
    private final String urlFront;
    private final SecureRandom aleatorio = new SecureRandom();

    public RecuperacaoSenhaService(UsuarioRepository usuarios, RedefinicaoSenhaRepository pedidos,
                                   PasswordEncoder senhas, List<EnviadorNotificacao> enviadores, Clock relogio,
                                   @Value("${app.front.url}") String urlFront) {
        this.usuarios = usuarios;
        this.pedidos = pedidos;
        this.senhas = senhas;
        this.email = enviadores.stream().filter(e -> e.canal() == CanalNotificacao.EMAIL).findFirst();
        this.relogio = relogio;
        this.urlFront = urlFront.endsWith("/") ? urlFront.substring(0, urlFront.length() - 1) : urlFront;
    }

    @Transactional
    public void pedir(String emailInformado) {
        Optional<Usuario> conta = usuarios.findByEmail(Usuario.normalizarEmail(emailInformado)).filter(Usuario::isAtivo);
        if (conta.isEmpty()) {
            return;
        }
        Usuario u = conta.get();
        if (email.isEmpty()) {
            log.warn("Pedido de nova senha da conta {}, mas o envio de e-mail está desligado", u.getId());
            return;
        }

        Instant agora = relogio.instant();
        if (pedidos.existsByUsuarioIdAndCriadoEmAfter(u.getId(), agora.minus(INTERVALO_MINIMO))) {
            return; // o link do pedido anterior continua valendo
        }
        pedidos.cancelarAbertos(u.getId(), agora);
        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        pedidos.save(new RedefinicaoSenha(u, hash(token), agora, agora.plus(VALIDADE)));

        try {
            email.get().enviar(u, "Criar uma senha nova", """
                    Recebemos um pedido para criar uma senha nova no Controle de Medicamentos.

                    Para criar a senha, abra este link (vale por 1 hora):
                    %s/redefinir-senha?token=%s

                    Se não foi você, ignore este e-mail: a sua senha continua a mesma.""".formatted(urlFront, token));
        } catch (RuntimeException e) {
            log.warn("Não foi possível enviar o e-mail de nova senha da conta {}", u.getId(), e);
        }
    }

    @Transactional
    public void redefinir(String token, String novaSenha) {
        Instant agora = relogio.instant();
        RedefinicaoSenha pedido = pedidos.findByTokenHash(hash(token))
                .filter(p -> p.valeEm(agora))
                .orElseThrow(() -> new RegraNegocioException(LINK_INVALIDO));
        Usuario u = pedido.getUsuario();
        if (!u.isAtivo()) {
            throw new RegraNegocioException(LINK_INVALIDO);
        }
        pedido.usar(agora);
        u.alterarSenha(senhas.encode(novaSenha), agora);
        usuarios.saveAndFlush(u);
    }

    private static String hash(String token) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(h);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
