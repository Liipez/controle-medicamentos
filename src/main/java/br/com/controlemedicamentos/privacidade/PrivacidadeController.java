package br.com.controlemedicamentos.privacidade;

import br.com.controlemedicamentos.compartilhado.UsuarioLogado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/usuarios/me")
@Tag(name = "Privacidade (LGPD)")
public class PrivacidadeController {

    private final PrivacidadeService service;

    public PrivacidadeController(PrivacidadeService service) {
        this.service = service;
    }

    @GetMapping("/dados")
    @Operation(summary = "Baixar uma cópia de todos os meus dados (JSON)")
    public ResponseEntity<MeusDados> dados(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("meus-dados.json").build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(service.exportar(UsuarioLogado.id(jwt)));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Apagar minha conta de vez",
            description = "Pede a senha. Apaga também os pacientes de quem você é o responsável, com todo o "
                    + "histórico deles, inclusive para os outros cuidadores. Não dá para desfazer.")
    public void excluir(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ExcluirContaRequest req) {
        service.excluirConta(UsuarioLogado.id(jwt), req.senha());
    }
}
