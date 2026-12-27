package br.com.controlemedicamentos.posologia;

import br.com.controlemedicamentos.compartilhado.UsuarioLogado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@Tag(name = "Posologias (receitas)")
public class PosologiaController {

    private final PosologiaService posologias;

    public PosologiaController(PosologiaService posologias) {
        this.posologias = posologias;
    }

    @PostMapping("/api/medicamentos/{medicamentoId}/posologias")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cadastra a receita de um medicamento e já cria as doses dos próximos 7 dias")
    public PosologiaResponse criar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID medicamentoId,
                                   @Valid @RequestBody PosologiaRequest req) {
        return posologias.criar(UsuarioLogado.id(jwt), medicamentoId, req);
    }

    @GetMapping("/api/medicamentos/{medicamentoId}/posologias")
    @Operation(summary = "Lista as receitas de um medicamento (ativas primeiro)")
    public List<PosologiaResponse> listar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID medicamentoId) {
        return posologias.listar(UsuarioLogado.id(jwt), medicamentoId);
    }

    @PutMapping("/api/posologias/{posologiaId}")
    @Operation(summary = "Muda a receita a partir de agora (encerra a antiga e cria a nova; o histórico fica)")
    public PosologiaResponse editar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID posologiaId,
                                    @Valid @RequestBody PosologiaRequest req) {
        return posologias.editar(UsuarioLogado.id(jwt), posologiaId, req);
    }

    @PostMapping("/api/posologias/{posologiaId}/encerrar")
    @Operation(summary = "Encerra uma receita: as doses futuras somem, o histórico fica")
    public PosologiaResponse encerrar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID posologiaId) {
        return posologias.encerrar(UsuarioLogado.id(jwt), posologiaId);
    }
}
