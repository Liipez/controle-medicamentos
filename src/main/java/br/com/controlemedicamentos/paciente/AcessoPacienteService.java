package br.com.controlemedicamentos.paciente;

import br.com.controlemedicamentos.compartilhado.AcessoNegadoException;
import br.com.controlemedicamentos.compartilhado.RecursoNaoEncontradoException;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * O "porteiro" dos dados de um paciente. TODA operação sobre um paciente (ou sobre
 * algo dele: medicamento, posologia, dose, relatório) deve passar por aqui antes.
 *
 * <ul>
 *   <li>Sem vínculo ATIVO → 404, e não 403: para quem não tem acesso, o paciente
 *       "não existe". Um 403 confirmaria que aquele ID é de alguém.</li>
 *   <li>Com vínculo, mas sem a permissão pedida → 403.</li>
 * </ul>
 */
@Service
public class AcessoPacienteService {

    private final VinculoCuidadoRepository vinculos;

    public AcessoPacienteService(VinculoCuidadoRepository vinculos) {
        this.vinculos = vinculos;
    }

    /** Pode ver os dados do paciente. */
    public VinculoCuidado exigirAcesso(UUID usuarioId, UUID pacienteId) {
        return vinculos.findByUsuarioIdAndPacienteIdAndStatus(usuarioId, pacienteId, StatusVinculo.ATIVO)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Paciente não encontrado"));
    }

    /** Pode alterar medicamentos, posologias e estoque do paciente. */
    public VinculoCuidado exigirEdicao(UUID usuarioId, UUID pacienteId) {
        VinculoCuidado vinculo = exigirAcesso(usuarioId, pacienteId);
        if (!vinculo.isPodeEditar()) {
            throw new AcessoNegadoException("Você não tem permissão para alterar os dados deste paciente");
        }
        return vinculo;
    }

    /** É o responsável: só ele exclui o paciente e convida ou remove pessoas. */
    public VinculoCuidado exigirResponsavel(UUID usuarioId, UUID pacienteId) {
        VinculoCuidado vinculo = exigirAcesso(usuarioId, pacienteId);
        if (vinculo.getPapel() != PapelVinculo.RESPONSAVEL) {
            throw new AcessoNegadoException("Só o responsável pelo paciente pode fazer isso");
        }
        return vinculo;
    }

    /** Pode marcar doses como tomadas/puladas. */
    public VinculoCuidado exigirRegistroDeDose(UUID usuarioId, UUID pacienteId) {
        VinculoCuidado vinculo = exigirAcesso(usuarioId, pacienteId);
        if (!vinculo.isPodeRegistrarDose()) {
            throw new AcessoNegadoException("Você não tem permissão para registrar doses deste paciente");
        }
        return vinculo;
    }
}
