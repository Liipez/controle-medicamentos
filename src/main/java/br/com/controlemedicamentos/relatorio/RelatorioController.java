package br.com.controlemedicamentos.relatorio;

import br.com.controlemedicamentos.compartilhado.UsuarioLogado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/pacientes/{pacienteId}/relatorio")
@Tag(name = "Relatório")
public class RelatorioController {

    private final RelatorioService service;
    private final RelatorioPdf pdf;

    public RelatorioController(RelatorioService service, RelatorioPdf pdf) {
        this.service = service;
        this.pdf = pdf;
    }

    @GetMapping(produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(summary = "Relatório de adesão em PDF (para levar ao médico)",
            description = "Sem datas: últimos 30 dias. Período máximo: 366 dias.")
    public ResponseEntity<byte[]> pdf(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID pacienteId,
            @Parameter(example = "2026-11-01") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @Parameter(example = "2026-11-30") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {

        RelatorioAdesao relatorio = service.montar(UsuarioLogado.id(jwt), pacienteId, de, ate);
        String arquivo = "relatorio-adesao-" + relatorio.de() + "-a-" + relatorio.ate() + ".pdf";
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(arquivo).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")   // dado de saúde: não guardar em cache
                .body(pdf.gerar(relatorio));
    }
}
