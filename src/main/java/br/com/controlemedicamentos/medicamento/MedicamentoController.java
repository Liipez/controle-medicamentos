package br.com.controlemedicamentos.medicamento;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@Tag(name = "Medicamentos")
public class MedicamentoController {

    private final MedicamentoService medicamentos;

    public MedicamentoController(MedicamentoService medicamentos) {
        this.medicamentos = medicamentos;
    }

    @PostMapping("/api/pacientes/{pacienteId}/medicamentos")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cadastra um remédio do paciente (pode já informar quanto tem em casa)")
    public MedicamentoResponse criar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID pacienteId,
                                     @Valid @RequestBody MedicamentoRequest req) {
        return medicamentos.criar(UsuarioLogado.id(jwt), pacienteId, req);
    }

    @GetMapping("/api/pacientes/{pacienteId}/medicamentos")
    @Operation(summary = "Lista os remédios do paciente, com estoque e quantos dias ainda dá")
    public List<MedicamentoResponse> listar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID pacienteId,
                                            @RequestParam(defaultValue = "false") boolean incluirInativos) {
        return medicamentos.listar(UsuarioLogado.id(jwt), pacienteId, incluirInativos);
    }

    @GetMapping("/api/medicamentos/{medicamentoId}")
    @Operation(summary = "Detalhe de um remédio")
    public MedicamentoResponse buscar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID medicamentoId) {
        return medicamentos.buscar(UsuarioLogado.id(jwt), medicamentoId);
    }

    @PutMapping("/api/medicamentos/{medicamentoId}")
    @Operation(summary = "Corrige nome, unidade, concentração e instruções (não mexe no estoque)")
    public MedicamentoResponse editar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID medicamentoId,
                                      @Valid @RequestBody MedicamentoEdicaoRequest req) {
        return medicamentos.editar(UsuarioLogado.id(jwt), medicamentoId, req);
    }

    @PostMapping("/api/medicamentos/{medicamentoId}/reativar")
    @Operation(summary = "Voltou a tomar: o remédio parado volta para a lista (cadastre a receita de novo)")
    public MedicamentoResponse reativar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID medicamentoId) {
        return medicamentos.reativar(UsuarioLogado.id(jwt), medicamentoId);
    }

    @PostMapping("/api/medicamentos/{medicamentoId}/desativar")
    @Operation(summary = "Parou de tomar: encerra as receitas e apaga as doses futuras (o histórico fica)")
    public MedicamentoResponse desativar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID medicamentoId) {
        return medicamentos.desativar(UsuarioLogado.id(jwt), medicamentoId);
    }
}
