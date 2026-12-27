package br.com.controlemedicamentos.usuario;

import br.com.controlemedicamentos.compartilhado.UsuarioLogado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import br.com.controlemedicamentos.auth.TokenResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.UNAUTHORIZED;

@RestController
@RequestMapping("/api/usuarios")
@Tag(name = "Usuários")
public class UsuarioController {

    private final UsuarioRepository usuarios;
    private final ContaService conta;

    public UsuarioController(UsuarioRepository usuarios, ContaService conta) {
        this.usuarios = usuarios;
        this.conta = conta;
    }

    @PutMapping("/me")
    @Operation(summary = "Muda nome e e-mail (mudar o e-mail pede a senha atual)")
    public UsuarioResponse alterarDados(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AlterarDadosRequest req) {
        return conta.alterarDados(UsuarioLogado.id(jwt), req);
    }

    @PutMapping("/me/senha")
    @Operation(summary = "Troca a senha e devolve um token novo (os outros aparelhos são desconectados)")
    public TokenResponse trocarSenha(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TrocarSenhaRequest req) {
        return conta.trocarSenha(UsuarioLogado.id(jwt), req);
    }

    @GetMapping("/me")
    @Operation(summary = "Dados do usuário dono do token")
    public UsuarioResponse eu(@AuthenticationPrincipal Jwt jwt) {
        return usuarios.findById(UsuarioLogado.id(jwt))
                .filter(Usuario::isAtivo)
                .map(UsuarioResponse::de)
                // Token válido, mas a conta foi apagada/desativada depois de emitido
                .orElseThrow(() -> new ResponseStatusException(UNAUTHORIZED));
    }
}
