package br.com.controlemedicamentos.compras;

import br.com.controlemedicamentos.compartilhado.UsuarioLogado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Tag(name = "Compras")
public class ComprasController {

    private final ComprasService service;

    public ComprasController(ComprasService service) {
        this.service = service;
    }

    @GetMapping("/api/compras")
    @Operation(summary = "Lista de compras: o que acaba em até 7 dias (ou já está acabando), de todos os seus pacientes",
            description = "Quanto comprar cobre 30 dias de uso. Remédio sem receita em uso não entra.")
    public List<ComprasResponse> compras(@AuthenticationPrincipal Jwt jwt) {
        return service.listar(UsuarioLogado.id(jwt));
    }
}
