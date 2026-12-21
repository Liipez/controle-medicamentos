package br.com.controlemedicamentos.relatorio;

import br.com.controlemedicamentos.compartilhado.UsuarioLogado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@Tag(name = "Painel")
public class PainelController {

    private final PainelService service;

    public PainelController(PainelService service) {
        this.service = service;
    }

    @GetMapping("/api/pacientes/{pacienteId}/painel")
    @Operation(summary = "Painel de adesão: resumo, dia a dia, por remédio e estoque acabando",
            description = "Os últimos N dias terminando hoje (padrão 7, máximo 90).")
    public PainelResponse painel(@AuthenticationPrincipal Jwt jwt,
                                 @PathVariable UUID pacienteId,
                                 @Parameter(example = "7") @RequestParam(required = false) Integer dias) {
        return service.montar(UsuarioLogado.id(jwt), pacienteId, dias);
    }
}
