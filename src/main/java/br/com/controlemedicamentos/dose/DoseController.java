package br.com.controlemedicamentos.dose;

import br.com.controlemedicamentos.compartilhado.UsuarioLogado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@Tag(name = "Agenda e doses")
public class DoseController {

    private final DoseService doses;

    public DoseController(DoseService doses) {
        this.doses = doses;
    }

    @GetMapping("/api/agenda")
    @Operation(summary = "Agenda do dia de todos os pacientes que você acompanha (sem data: hoje)")
    public List<AgendaResponse> agendaDeTodos(
            @AuthenticationPrincipal Jwt jwt,
            @Parameter(example = "2026-12-05") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return doses.agendaDeTodos(UsuarioLogado.id(jwt), data);
    }

    @GetMapping("/api/pacientes/{pacienteId}/agenda")
    @Operation(summary = "Agenda do dia de um paciente (sem data: hoje, no horário dele)")
    public AgendaResponse agenda(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID pacienteId,
            @Parameter(example = "2026-12-05") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return doses.agenda(UsuarioLogado.id(jwt), pacienteId, data);
    }

    @PostMapping("/api/doses/{doseId}/tomar")
    @Operation(summary = "Tomei: marca a dose e dá baixa no estoque")
    public RegistroDoseResponse tomar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID doseId,
                                      @RequestBody(required = false) TomarDoseRequest req) {
        return doses.tomar(UsuarioLogado.id(jwt), doseId, req);
    }

    @PostMapping("/api/doses/{doseId}/desfazer")
    @Operation(summary = "Desfaz o Tomei / Pulei (devolve ao estoque). Até o fim do dia seguinte")
    public RegistroDoseResponse desfazer(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID doseId) {
        return doses.desfazer(UsuarioLogado.id(jwt), doseId);
    }

    @PostMapping("/api/doses/{doseId}/pular")
    @Operation(summary = "Pulei: marca a dose como pulada, com o motivo (não mexe no estoque)")
    public RegistroDoseResponse pular(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID doseId,
                                      @Valid @RequestBody PularDoseRequest req) {
        return doses.pular(UsuarioLogado.id(jwt), doseId, req);
    }
}
