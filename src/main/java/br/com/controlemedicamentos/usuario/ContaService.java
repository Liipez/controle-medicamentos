package br.com.controlemedicamentos.usuario;

import br.com.controlemedicamentos.auth.TokenResponse;
import br.com.controlemedicamentos.auth.TokenService;
import br.com.controlemedicamentos.compartilhado.AcessoNegadoException;
import br.com.controlemedicamentos.compartilhado.ConflitoException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.util.UUID;

import static org.springframework.http.HttpStatus.UNAUTHORIZED;

/** Minha conta: mudar nome e e-mail, trocar a senha. */
@Service
public class ContaService {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder senhas;
    private final TokenService tokens;
    private final Clock relogio;

    public ContaService(UsuarioRepository usuarios, PasswordEncoder senhas, TokenService tokens, Clock relogio) {
        this.usuarios = usuarios;
        this.senhas = senhas;
        this.tokens = tokens;
        this.relogio = relogio;
    }

    /** Mudar o e-mail pede a senha: é o que dá acesso à conta (e ao "Esqueci minha senha"). */
    @Transactional
    public UsuarioResponse alterarDados(UUID usuarioId, AlterarDadosRequest req) {
        Usuario u = ativo(usuarioId);
        String email = Usuario.normalizarEmail(req.email());
        if (!email.equals(u.getEmail())) {
            exigirSenha(u, req.senhaAtual());
            if (usuarios.existsByEmail(email)) {
                throw new ConflitoException("Este e-mail já tem conta");
            }
            u.alterarEmail(email);
        }
        u.alterarNome(req.nome());
        try {
            usuarios.saveAndFlush(u);
        } catch (DataIntegrityViolationException e) {
            // Duas contas mudando para o mesmo e-mail ao mesmo tempo: o índice único decide.
            throw new ConflitoException("Este e-mail já tem conta");
        }
        return UsuarioResponse.de(u);
    }

    /** Troca a senha e devolve um token novo: os tokens de antes (outros aparelhos) deixam de valer. */
    @Transactional
    public TokenResponse trocarSenha(UUID usuarioId, TrocarSenhaRequest req) {
        Usuario u = ativo(usuarioId);
        exigirSenha(u, req.senhaAtual());
        u.alterarSenha(senhas.encode(req.novaSenha()), relogio.instant());
        return tokens.gerar(u);
    }

    private void exigirSenha(Usuario u, String senha) {
        if (senha == null || !senhas.matches(senha, u.getSenhaHash())) {
            throw new AcessoNegadoException("Senha incorreta");
        }
    }

    private Usuario ativo(UUID usuarioId) {
        return usuarios.findById(usuarioId)
                .filter(Usuario::isAtivo)
                .orElseThrow(() -> new ResponseStatusException(UNAUTHORIZED));
    }
}
