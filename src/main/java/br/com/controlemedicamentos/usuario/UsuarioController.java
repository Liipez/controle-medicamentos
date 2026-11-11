package br.com.controlemedicamentos.usuario;

import br.com.controlemedicamentos.compartilhado.UsuarioLogado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.UNAUTHORIZED;

@RestController
@RequestMapping("/api/usuarios")
@Tag(name = "Usuários")
public class UsuarioController {

    private final UsuarioRepository usuarios;

    public UsuarioController(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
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
