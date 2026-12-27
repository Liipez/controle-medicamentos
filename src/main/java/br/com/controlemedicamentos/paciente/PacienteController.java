package br.com.controlemedicamentos.paciente;

import br.com.controlemedicamentos.compartilhado.UsuarioLogado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/pacientes")
@Tag(name = "Pacientes")
public class PacienteController {

    private final PacienteService pacientes;

    public PacienteController(PacienteService pacientes) {
        this.pacientes = pacientes;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cadastra um paciente; quem cadastra vira o responsável")
    public PacienteResponse criar(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PacienteRequest req) {
        return pacientes.criar(UsuarioLogado.id(jwt), req);
    }

    @GetMapping
    @Operation(summary = "Lista os pacientes que você pode ver")
    public List<PacienteResponse> listar(@AuthenticationPrincipal Jwt jwt) {
        return pacientes.listar(UsuarioLogado.id(jwt));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Corrige nome, nascimento e observações (precisa poder editar)")
    public PacienteResponse editar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                   @Valid @RequestBody PacienteRequest req) {
        return pacientes.editar(UsuarioLogado.id(jwt), id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Exclui o paciente com tudo dele (só o responsável)")
    public void excluir(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        pacientes.excluir(UsuarioLogado.id(jwt), id);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalhe de um paciente")
    public PacienteResponse buscar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return pacientes.buscar(UsuarioLogado.id(jwt), id);
    }
}