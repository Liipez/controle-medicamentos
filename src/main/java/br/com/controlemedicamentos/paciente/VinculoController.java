package br.com.controlemedicamentos.paciente;

import br.com.controlemedicamentos.compartilhado.UsuarioLogado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@Tag(name = "Familiares e cuidadores")
public class VinculoController {

    private final VinculoService vinculos;

    public VinculoController(VinculoService vinculos) {
        this.vinculos = vinculos;
    }

    @PostMapping("/api/pacientes/{pacienteId}/convites")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Convida alguém (que já tem conta) para ajudar a cuidar; só o responsável convida")
    public VinculoResponse convidar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID pacienteId,
                                    @Valid @RequestBody ConviteRequest req) {
        return vinculos.convidar(UsuarioLogado.id(jwt), pacienteId, req);
    }

    @GetMapping("/api/pacientes/{pacienteId}/vinculos")
    @Operation(summary = "Quem cuida do paciente, e os convites ainda sem resposta")
    public List<VinculoResponse> listar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID pacienteId) {
        return vinculos.listarDoPaciente(UsuarioLogado.id(jwt), pacienteId);
    }

    @GetMapping("/api/convites")
    @Operation(summary = "Convites que você recebeu e ainda não respondeu")
    public List<VinculoResponse> meusConvites(@AuthenticationPrincipal Jwt jwt) {
        return vinculos.meusConvites(UsuarioLogado.id(jwt));
    }

    @PostMapping("/api/convites/{vinculoId}/aceitar")
    @Operation(summary = "Aceita um convite: o paciente passa a aparecer para você")
    public VinculoResponse aceitar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID vinculoId) {
        return vinculos.aceitar(UsuarioLogado.id(jwt), vinculoId);
    }

    @PostMapping("/api/convites/{vinculoId}/recusar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Recusa um convite")
    public void recusar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID vinculoId) {
        vinculos.recusar(UsuarioLogado.id(jwt), vinculoId);
    }

    @PutMapping("/api/vinculos/{vinculoId}/permissoes")
    @Operation(summary = "Muda o que a pessoa pode fazer; só o responsável")
    public VinculoResponse permissoes(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID vinculoId,
                                      @RequestBody PermissoesRequest req) {
        return vinculos.alterarPermissoes(UsuarioLogado.id(jwt), vinculoId, req);
    }

    @DeleteMapping("/api/vinculos/{vinculoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "O responsável remove alguém, ou você sai do cuidado deste paciente")
    public void remover(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID vinculoId) {
        vinculos.remover(UsuarioLogado.id(jwt), vinculoId);
    }
}
