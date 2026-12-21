package br.com.controlemedicamentos.medicamento;

import br.com.controlemedicamentos.compartilhado.UsuarioLogado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/medicamentos/{medicamentoId}/estoque")
@Tag(name = "Estoque")
public class EstoqueController {

    private final EstoqueService estoque;

    public EstoqueController(EstoqueService estoque) {
        this.estoque = estoque;
    }

    @GetMapping
    @Operation(summary = "Saldo, quantos dias ainda dá e o histórico de movimentações")
    public EstoqueResponse ver(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID medicamentoId) {
        return estoque.ver(UsuarioLogado.id(jwt), medicamentoId);
    }

    @PostMapping("/entradas")
    @Operation(summary = "Chegou remédio: soma no estoque")
    public EstoqueResponse entrada(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID medicamentoId,
                                   @Valid @RequestBody EntradaEstoqueRequest req) {
        return estoque.entrada(UsuarioLogado.id(jwt), medicamentoId, req);
    }

    @PostMapping("/ajustes")
    @Operation(summary = "Corrige o saldo (positivo soma, negativo subtrai); o motivo fica no histórico")
    public EstoqueResponse ajuste(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID medicamentoId,
                                  @Valid @RequestBody AjusteEstoqueRequest req) {
        return estoque.ajuste(UsuarioLogado.id(jwt), medicamentoId, req);
    }

    @PutMapping("/aviso")
    @Operation(summary = "Com quantos dias de antecedência avisar que está acabando")
    public EstoqueResponse aviso(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID medicamentoId,
                                 @Valid @RequestBody AvisoEstoqueRequest req) {
        return estoque.alterarAviso(UsuarioLogado.id(jwt), medicamentoId, req);
    }
}
