package br.com.controlemedicamentos.paciente;

import br.com.controlemedicamentos.compartilhado.AcessoNegadoException;
import br.com.controlemedicamentos.compartilhado.ConflitoException;
import br.com.controlemedicamentos.compartilhado.RecursoNaoEncontradoException;
import br.com.controlemedicamentos.compartilhado.RegraNegocioException;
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

    private static final Set<PapelVinculo> PAPEIS_CONVIDAVEIS = Set.of(PapelVinculo.CUIDADOR, PapelVinculo.FAMILIAR);

    private final VinculoCuidadoRepository vinculos;
    private final UsuarioRepository usuarios;
    private final AcessoPacienteService acesso;
    private final Clock relogio;

    public VinculoService(VinculoCuidadoRepository vinculos, UsuarioRepository usuarios,
                          AcessoPacienteService acesso, Clock relogio) {
        this.vinculos = vinculos;
        this.usuarios = usuarios;
        this.acesso = acesso;
        this.relogio = relogio;
    }

    @Transactional
    public VinculoResponse convidar(UUID usuarioId, UUID pacienteId, ConviteRequest req) {
        VinculoCuidado meu = exigirResponsavel(usuarioId, pacienteId);
        if (!PAPEIS_CONVIDAVEIS.contains(req.papel())) {
            throw new RegraNegocioException("Convide como CUIDADOR ou FAMILIAR");
        }
        // Revela se o e-mail tem conta, mas só para quem já é responsável por um paciente.
        // Sem isso o convite não teria para quem ir (a pessoa precisa entrar para aceitar).
        Usuario convidado = usuarios.findByEmail(Usuario.normalizarEmail(req.email()))
                .filter(Usuario::isAtivo)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Não há conta com este e-mail. Peça para a pessoa se cadastrar no app e convide de novo."));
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
        return VinculoResponse.de(vinculos.save(convite));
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
        convite.aceitar(relogio.instant());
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
        boolean souEu = alvo.getUsuario().getId().equals(usuarioId);
        if (!souEu) {
            exigirResponsavel(usuarioId, alvo.getPaciente().getId());
        }
        alvo.revogar(relogio.instant());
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
        boolean souEu = v.getUsuario().getId().equals(usuarioId);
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
                .filter(v -> v.getUsuario().getId().equals(usuarioId))
                .filter(v -> v.getStatus() == StatusVinculo.PENDENTE)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Convite não encontrado"));
    }
}
