package br.com.controlemedicamentos.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Autenticação")
@SecurityRequirements // rotas públicas: sem cadeado no Swagger
public class AuthController {

    private final AuthService auth;
    private final RecuperacaoSenhaService recuperacao;

    public AuthController(AuthService auth, RecuperacaoSenhaService recuperacao) {
        this.auth = auth;
        this.recuperacao = recuperacao;
    }

    @PostMapping("/cadastro")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cria uma conta e já devolve o token de acesso")
    public TokenResponse cadastrar(@Valid @RequestBody CadastroRequest req) {
        return auth.cadastrar(req);
    }

    @PostMapping("/login")
    @Operation(summary = "Entra com e-mail e senha e devolve o token de acesso")
    public TokenResponse login(@Valid @RequestBody LoginRequest req) {
        return auth.autenticar(req);
    }

    @PostMapping("/esqueci-senha")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Manda por e-mail um link para criar uma senha nova (responde igual com ou sem conta)")
    public void esqueciSenha(@Valid @RequestBody EsqueciSenhaRequest req) {
        recuperacao.pedir(req.email());
    }

    @PostMapping("/redefinir-senha")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cria a senha nova com o token do link (vale 1 hora, uma vez só)")
    public void redefinirSenha(@Valid @RequestBody RedefinirSenhaRequest req) {
        recuperacao.redefinir(req.token(), req.novaSenha());
    }
}
