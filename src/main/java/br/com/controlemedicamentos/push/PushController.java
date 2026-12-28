package br.com.controlemedicamentos.push;

import br.com.controlemedicamentos.compartilhado.UsuarioLogado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/push")
@Tag(name = "Avisos no celular")
public class PushController {

    private final PushService service;

    public PushController(PushService service) {
        this.service = service;
    }

    @GetMapping("/chave-publica")
    @Operation(summary = "Chave pública VAPID, que o navegador usa para se inscrever")
    public Map<String, String> chavePublica() {
        return Map.of("chave", service.chavePublica());
    }

    @PostMapping("/inscricoes")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Este aparelho passa a receber avisos")
    public void inscrever(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody InscricaoRequest req) {
        service.inscrever(UsuarioLogado.id(jwt), req);
    }

    @DeleteMapping("/inscricoes")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Este aparelho deixa de receber avisos")
    public void desinscrever(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody DesinscricaoRequest req) {
        service.desinscrever(UsuarioLogado.id(jwt), req.endpoint());
    }
}
