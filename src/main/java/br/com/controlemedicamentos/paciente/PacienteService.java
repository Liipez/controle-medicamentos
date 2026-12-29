package br.com.controlemedicamentos.paciente;

import br.com.controlemedicamentos.compartilhado.ConflitoException;
import br.com.controlemedicamentos.historico.DetalheEvento;
import br.com.controlemedicamentos.historico.HistoricoService;
import br.com.controlemedicamentos.historico.TipoEvento;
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

    private final HistoricoService historico;

    public PacienteService(PacienteRepository pacientes, VinculoCuidadoRepository vinculos,
                           UsuarioRepository usuarios, AcessoPacienteService acesso, HistoricoService historico,
                           Clock relogio) {
        this.historico = historico;
        this.pacientes = pacientes;
        this.vinculos = vinculos;
        this.usuarios = usuarios;
        this.acesso = acesso;
        this.relogio = relogio;
    }

    @Transactional
    public PacienteResponse criar(UUID usuarioId, PacienteRequest req) {
        Usuario usuario = usuarios.getReferenceById(usuarioId);
        Paciente paciente = new Paciente(req.nome(), req.dataNascimento());
        paciente.alterarObservacoes(req.observacoes());
        if (req.ehParaMim()) {
            if (pacientes.existsByUsuarioId(usuarioId)) {
                throw new ConflitoException("Você já tem o seu próprio cadastro de remédios");
            }
            paciente.ligarConta(usuario);
        }
        pacientes.save(paciente);

        VinculoCuidado meu = vinculos.save(VinculoCuidado.responsavel(usuario, paciente, relogio.instant()));

        return PacienteResponse.de(paciente, meu);
    }

    @Transactional(readOnly = true)
    public List<PacienteResponse> listar(UUID usuarioId) {
        return pacientes.findVisiveisPor(usuarioId).stream()
                .map(p -> PacienteResponse.de(p, acesso.exigirAcesso(usuarioId, p.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public PacienteResponse buscar(UUID usuarioId, UUID pacienteId) {
        VinculoCuidado vinculo = acesso.exigirAcesso(usuarioId, pacienteId);

        Paciente paciente = vinculo.getPaciente();

        return PacienteResponse.de(paciente, vinculo);
    }

    @Transactional
    public PacienteResponse editar(UUID usuarioId, UUID pacienteId, PacienteRequest req) {
        VinculoCuidado vinculo = acesso.exigirEdicao(usuarioId, pacienteId);
        Paciente paciente = vinculo.getPaciente();
        paciente.alterarDados(req.nome().trim(), req.dataNascimento(), req.observacoes());
        // Sem dizer o quê: observações são dado de saúde e não vão para o histórico.
        historico.registrar(paciente, TipoEvento.PACIENTE_EDITADO, usuarioId, DetalheEvento.nenhum(), relogio.instant());
        return PacienteResponse.de(paciente, vinculo);
    }

    /** Apaga o paciente com tudo dele (remédios, receitas, doses, estoque, vínculos). Só o responsável. */
    @Transactional
    public void excluir(UUID usuarioId, UUID pacienteId) {
        acesso.exigirResponsavel(usuarioId, pacienteId);
        pacientes.excluirComTudo(List.of(pacienteId));
    }
}