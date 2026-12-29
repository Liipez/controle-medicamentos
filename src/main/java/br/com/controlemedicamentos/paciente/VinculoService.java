package br.com.controlemedicamentos.paciente;

import br.com.controlemedicamentos.compartilhado.AcessoNegadoException;
import br.com.controlemedicamentos.compartilhado.ConflitoException;
import br.com.controlemedicamentos.compartilhado.RecursoNaoEncontradoException;
import br.com.controlemedicamentos.compartilhado.RegraNegocioException;
import br.com.controlemedicamentos.historico.DetalheEvento;
import br.com.controlemedicamentos.historico.HistoricoService;
import br.com.controlemedicamentos.historico.TipoEvento;
import br.com.controlemedicamentos.usuario.Usuario;
import br.com.controlemedicamentos.usuario.UsuarioRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * O "círculo de cuidado": o responsável convida outras pessoas, que aceitam ou recusam,
 * e define o que cada uma pode fazer.
 *
 * <p>Regras:
 * <ul>
 *   <li>Só o RESPONSÁVEL convida, muda permissões e remove pessoas.</li>
 *   <li>Qualquer um pode sair por conta própria, menos o responsável (o paciente ficaria sem dono).</li>
 *   <li>O convidado precisa já ter conta no app (o convite é pelo e-mail dela).</li>
 * </ul>
 */
@Service
public class VinculoService {

    private static final Set<PapelVinculo> PAPEIS_CONVIDAVEIS = Set.of(PapelVinculo.CUIDADOR, PapelVinculo.FAMILIAR,
            PapelVinculo.PROPRIO_PACIENTE);
    private static final Set<StatusVinculo> EM_ABERTO = Set.of(StatusVinculo.PENDENTE, StatusVinculo.ATIVO);

    private final VinculoCuidadoRepository vinculos;
    private final UsuarioRepository usuarios;
    private final PacienteRepository pacientes;
    private final AcessoPacienteService acesso;
    private final Clock relogio;

    private final HistoricoService historico;

    public VinculoService(VinculoCuidadoRepository vinculos, UsuarioRepository usuarios,
                          PacienteRepository pacientes, AcessoPacienteService acesso, HistoricoService historico,
                          Clock relogio) {
        this.historico = historico;
        this.vinculos = vinculos;
        this.pacientes = pacientes;
        this.usuarios = usuarios;
        this.acesso = acesso;
        this.relogio = relogio;
    }

    @Transactional
    public VinculoResponse convidar(UUID usuarioId, UUID pacienteId, ConviteRequest req) {
        VinculoCuidado meu = exigirResponsavel(usuarioId, pacienteId);
        if (!PAPEIS_CONVIDAVEIS.contains(req.papel())) {
            throw new RegraNegocioException("Convide como CUIDADOR, FAMILIAR ou PROPRIO_PACIENTE");
        }
        if (req.papel() == PapelVinculo.PROPRIO_PACIENTE) {
            if (meu.getPaciente().getUsuario() != null) {
                throw new ConflitoException("Este paciente já tem acesso próprio");
            }
            if (vinculos.existsByPacienteIdAndPapelAndStatusIn(pacienteId, PapelVinculo.PROPRIO_PACIENTE, EM_ABERTO)) {
                throw new ConflitoException("O próprio paciente já foi convidado");
            }
        }
        String email = Usuario.normalizarEmail(req.email());
        Usuario convidado = usuarios.findByEmail(email).filter(Usuario::isAtivo).orElse(null);
        if (convidado == null) {
            // Ainda sem conta: o convite fica guardado pelo e-mail até a pessoa se cadastrar.
            if (vinculos.existsByPacienteIdAndEmailConvidadoAndStatus(pacienteId, email, StatusVinculo.PENDENTE)) {
                throw new ConflitoException("Esta pessoa já tem um convite esperando resposta");
            }
            VinculoCuidado convite = VinculoCuidado.conviteParaEmail(email, meu.getPaciente(), req.papel(),
                    meu.getUsuario(), req.podeEditar());
            convite.alterarPermissoes(req.podeEditar(), req.podeRegistrarDose(), req.recebeAlertas());
            evento(meu.getPaciente(), TipoEvento.PESSOA_CONVIDADA, usuarioId, email);
            return VinculoResponse.de(vinculos.save(convite));
        }
        if (convidado.getId().equals(usuarioId)) {
            throw new RegraNegocioException("Você já é o responsável por este paciente");
        }

        vinculos.findByUsuarioIdAndPacienteId(convidado.getId(), pacienteId).ifPresent(existente -> {
            switch (existente.getStatus()) {
                case ATIVO -> throw new ConflitoException("Esta pessoa já ajuda a cuidar do paciente");
                case PENDENTE -> throw new ConflitoException("Esta pessoa já tem um convite esperando resposta");
                case REVOGADO -> {
                    // Saiu ou foi removida antes: o convite novo substitui o vínculo antigo
                    vinculos.delete(existente);
                    vinculos.flush();
                }
            }
        });

        VinculoCuidado convite = VinculoCuidado.convite(convidado, meu.getPaciente(), req.papel(),
                meu.getUsuario(), req.podeEditar());
        convite.alterarPermissoes(req.podeEditar(), req.podeRegistrarDose(), req.recebeAlertas());
        evento(meu.getPaciente(), TipoEvento.PESSOA_CONVIDADA, usuarioId, convidado.getNome());
        return VinculoResponse.de(vinculos.save(convite));
    }

    private void evento(Paciente paciente, TipoEvento tipo, UUID autorId, String texto) {
        historico.registrar(paciente, tipo, autorId, DetalheEvento.texto(texto), relogio.instant());
    }

    /** Conta nova: os convites guardados pelo e-mail dela passam a ser dela (aparecem em Convites). */
    @Transactional
    public void ligarConvitesPendentes(Usuario novaConta) {
        for (VinculoCuidado convite : vinculos.findPendentesSemConta(novaConta.getEmail())) {
            convite.ligarConta(novaConta);
        }
    }

    /** Quem cuida do paciente e os convites ainda sem resposta. */
    @Transactional(readOnly = true)
    public List<VinculoResponse> listarDoPaciente(UUID usuarioId, UUID pacienteId) {
        acesso.exigirAcesso(usuarioId, pacienteId);
        return vinculos.findDoPaciente(pacienteId, Set.of(StatusVinculo.ATIVO, StatusVinculo.PENDENTE)).stream()
                .map(VinculoResponse::de)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<VinculoResponse> meusConvites(UUID usuarioId) {
        return vinculos.findDoUsuario(usuarioId, StatusVinculo.PENDENTE).stream()
                .map(VinculoResponse::de)
                .toList();
    }

    @Transactional
    public VinculoResponse aceitar(UUID usuarioId, UUID vinculoId) {
        VinculoCuidado convite = meuConvitePendente(usuarioId, vinculoId);
        if (convite.getPapel() == PapelVinculo.PROPRIO_PACIENTE) {
            if (pacientes.existsByUsuarioId(usuarioId)) {
                throw new ConflitoException("Você já tem o seu próprio cadastro de remédios");
            }
            if (convite.getPaciente().getUsuario() != null) {
                throw new ConflitoException("Este paciente já tem acesso próprio");
            }
            convite.getPaciente().ligarConta(convite.getUsuario());
        }
        convite.aceitar(relogio.instant());
        evento(convite.getPaciente(), TipoEvento.PESSOA_ENTROU, usuarioId, null);
        return VinculoResponse.de(convite);
    }

    @Transactional
    public void recusar(UUID usuarioId, UUID vinculoId) {
        meuConvitePendente(usuarioId, vinculoId).revogar(relogio.instant());
    }

    @Transactional
    public VinculoResponse alterarPermissoes(UUID usuarioId, UUID vinculoId, PermissoesRequest req) {
        VinculoCuidado alvo = vinculoVisivel(usuarioId, vinculoId);
        exigirResponsavel(usuarioId, alvo.getPaciente().getId());
        if (alvo.getStatus() == StatusVinculo.REVOGADO) {
            throw new RegraNegocioException("Esta pessoa não faz mais parte do cuidado deste paciente");
        }
        alvo.alterarPermissoes(req.podeEditar(), req.podeRegistrarDose(), req.recebeAlertas());
        return VinculoResponse.de(alvo);
    }

    /** O responsável remove alguém, ou a própria pessoa sai (ou cancela um convite enviado). */
    @Transactional
    public void remover(UUID usuarioId, UUID vinculoId) {
        VinculoCuidado alvo = vinculoVisivel(usuarioId, vinculoId);
        if (alvo.getPapel() == PapelVinculo.RESPONSAVEL) {
            throw new RegraNegocioException("O responsável não pode sair: o paciente ficaria sem ninguém. "
                    + "Para apagar tudo, exclua a conta ou o paciente.");
        }
        boolean souEu = alvo.eDe(usuarioId);
        if (!souEu) {
            exigirResponsavel(usuarioId, alvo.getPaciente().getId());
        }
        if (alvo.getPapel() == PapelVinculo.PROPRIO_PACIENTE && alvo.getUsuario() != null
                && alvo.getPaciente().eDaConta(alvo.getUsuario().getId())) {
            alvo.getPaciente().desligarConta();
        }
        alvo.revogar(relogio.instant());
        if (souEu) {
            evento(alvo.getPaciente(), TipoEvento.PESSOA_SAIU, usuarioId, null);
        } else {
            String quem = alvo.getUsuario() != null ? alvo.getUsuario().getNome() : alvo.getEmailConvidado();
            evento(alvo.getPaciente(), TipoEvento.PESSOA_REMOVIDA, usuarioId, quem);
        }
    }

    private VinculoCuidado exigirResponsavel(UUID usuarioId, UUID pacienteId) {
        VinculoCuidado meu = acesso.exigirAcesso(usuarioId, pacienteId);
        if (meu.getPapel() != PapelVinculo.RESPONSAVEL) {
            throw new AcessoNegadoException("Só o responsável pelo paciente pode convidar ou remover pessoas");
        }
        return meu;
    }

    /** 404 se o vínculo não existe ou se quem pede não tem acesso ao paciente dele. */
    private VinculoCuidado vinculoVisivel(UUID usuarioId, UUID vinculoId) {
        VinculoCuidado v = vinculos.findById(vinculoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Vínculo não encontrado"));
        boolean souEu = v.eDe(usuarioId);
        if (!souEu) {
            try {
                acesso.exigirAcesso(usuarioId, v.getPaciente().getId());
            } catch (RecursoNaoEncontradoException e) {
                throw new RecursoNaoEncontradoException("Vínculo não encontrado");
            }
        }
        return v;
    }

    private VinculoCuidado meuConvitePendente(UUID usuarioId, UUID vinculoId) {
        return vinculos.findById(vinculoId)
                .filter(v -> v.eDe(usuarioId))
                .filter(v -> v.getStatus() == StatusVinculo.PENDENTE)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Convite não encontrado"));
    }
}
