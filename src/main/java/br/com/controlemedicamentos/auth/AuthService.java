package br.com.controlemedicamentos.auth;

import br.com.controlemedicamentos.paciente.VinculoService;
import br.com.controlemedicamentos.usuario.Consentimento;
import br.com.controlemedicamentos.usuario.ConsentimentoRepository;
import br.com.controlemedicamentos.usuario.TipoConsentimento;
import br.com.controlemedicamentos.usuario.Usuario;
import br.com.controlemedicamentos.usuario.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

@Service
public class AuthService {

    private final UsuarioRepository usuarios;
    private final ConsentimentoRepository consentimentos;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokens;
    private final Clock relogio;
    private final String versaoTermos;
    private final VinculoService convites;

    /**
     * Hash de uma senha qualquer, usado quando o e-mail não existe. Assim o login
     * demora o mesmo tempo com ou sem conta, e ninguém descobre quais e-mails estão
     * cadastrados medindo o tempo de resposta.
     */
    private final String hashFalso;

    public AuthService(UsuarioRepository usuarios, ConsentimentoRepository consentimentos,
                       PasswordEncoder passwordEncoder, TokenService tokens, Clock relogio,
                       @Value("${app.termos.versao}") String versaoTermos, VinculoService convites) {
        this.convites = convites;
        this.usuarios = usuarios;
        this.consentimentos = consentimentos;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
        this.relogio = relogio;
        this.versaoTermos = versaoTermos;
        this.hashFalso = passwordEncoder.encode("senha-que-nao-existe");
    }

    /** Cria a conta, registra os consentimentos (LGPD) e já devolve o token: o usuário entra direto. */
    @Transactional
    public TokenResponse cadastrar(CadastroRequest req) {
        String email = Usuario.normalizarEmail(req.email());
        if (usuarios.existsByEmail(email)) {
            throw new EmailJaCadastradoException();
        }

        Usuario usuario;
        try {
            usuario = usuarios.saveAndFlush(new Usuario(req.nome(), email, passwordEncoder.encode(req.senha())));
        } catch (DataIntegrityViolationException e) {
            // Dois cadastros com o mesmo e-mail ao mesmo tempo: o índice único do banco decide.
            throw new EmailJaCadastradoException();
        }

        Instant agora = relogio.instant();
        consentimentos.save(new Consentimento(usuario, TipoConsentimento.TERMOS_DE_USO, versaoTermos, agora));
        consentimentos.save(new Consentimento(usuario, TipoConsentimento.TRATAMENTO_DADOS_SAUDE, versaoTermos, agora));
        convites.ligarConvitesPendentes(usuario);

        return tokens.gerar(usuario);
    }

    @Transactional(readOnly = true)
    public TokenResponse autenticar(LoginRequest req) {
        Optional<Usuario> encontrado = usuarios.findByEmail(Usuario.normalizarEmail(req.email()));

        // Sempre roda a verificação da senha, mesmo sem usuário (ver hashFalso).
        String hash = encontrado.map(Usuario::getSenhaHash).orElse(hashFalso);
        boolean senhaConfere = passwordEncoder.matches(req.senha(), hash);

        return encontrado
                .filter(u -> senhaConfere && u.isAtivo())
                .map(tokens::gerar)
                .orElseThrow(CredenciaisInvalidasException::new);
    }
}
