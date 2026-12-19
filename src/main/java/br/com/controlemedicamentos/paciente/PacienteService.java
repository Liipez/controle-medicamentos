package br.com.controlemedicamentos.paciente;

import br.com.controlemedicamentos.usuario.Usuario;
import br.com.controlemedicamentos.usuario.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

@Service
public class PacienteService {

    private final PacienteRepository pacientes;
    private final VinculoCuidadoRepository vinculos;
    private final UsuarioRepository usuarios;
    private final AcessoPacienteService acesso;
    private final Clock relogio;

    public PacienteService(PacienteRepository pacientes, VinculoCuidadoRepository vinculos,
                           UsuarioRepository usuarios, AcessoPacienteService acesso, Clock relogio) {
        this.pacientes = pacientes;
        this.vinculos = vinculos;
        this.usuarios = usuarios;
        this.acesso = acesso;
        this.relogio = relogio;
    }

    @Transactional
    public PacienteResponse criar(UUID usuarioId, PacienteRequest req) {
        Paciente paciente = new Paciente(req.nome(), req.dataNascimento());
        paciente.alterarObservacoes(req.observacoes());
        pacientes.save(paciente);

        Usuario usuario = usuarios.getReferenceById(usuarioId);
        vinculos.save(VinculoCuidado.responsavel(usuario, paciente, relogio.instant()));

        return PacienteResponse.de(paciente);
    }

    @Transactional(readOnly = true)
    public List<PacienteResponse> listar(UUID usuarioId) {
        return pacientes.findVisiveisPor(usuarioId).stream()
                .map(PacienteResponse::de)
                .toList();
    }

    @Transactional(readOnly = true)
    public PacienteResponse buscar(UUID usuarioId, UUID pacienteId) {
        VinculoCuidado vinculo = acesso.exigirAcesso(usuarioId, pacienteId);

        Paciente paciente = vinculo.getPaciente();

        return PacienteResponse.de(paciente);
    }
}