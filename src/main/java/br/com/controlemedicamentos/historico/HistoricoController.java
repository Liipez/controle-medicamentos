package br.com.controlemedicamentos.historico;

import br.com.controlemedicamentos.compartilhado.UsuarioLogado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@Tag(name = "Histórico")
public class HistoricoController {

    private final HistoricoService service;

    public HistoricoController(HistoricoService service) {
        this.service = service;
    }

    @GetMapping("/api/pacientes/{pacienteId}/historico")
    @Operation(summary = "Quem fez o quê e quando, do mais recente para o mais antigo (50 por vez)",
            description = "Para a próxima página, passe em antesDe o id do último evento recebido.")
    public HistoricoResponse historico(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID pacienteId,
                                       @RequestParam(required = false) UUID antesDe) {
        return service.listar(UsuarioLogado.id(jwt), pacienteId, antesDe);
    }
}
