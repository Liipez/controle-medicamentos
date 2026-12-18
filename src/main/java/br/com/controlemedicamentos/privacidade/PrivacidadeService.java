package br.com.controlemedicamentos.privacidade;

import br.com.controlemedicamentos.compartilhado.AcessoNegadoException;
import br.com.controlemedicamentos.dose.Dose;
import br.com.controlemedicamentos.dose.DoseRepository;
import br.com.controlemedicamentos.medicamento.EstoqueRepository;
import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.medicamento.MedicamentoRepository;
import br.com.controlemedicamentos.medicamento.MovimentacaoEstoqueRepository;
import br.com.controlemedicamentos.notificacao.NotificacaoRepository;
import br.com.controlemedicamentos.paciente.Paciente;
import br.com.controlemedicamentos.paciente.PacienteRepository;
import br.com.controlemedicamentos.paciente.VinculoCuidadoRepository;
import br.com.controlemedicamentos.posologia.PosologiaRepository;
import br.com.controlemedicamentos.posologia.PosologiaResponse;
import br.com.controlemedicamentos.usuario.ConsentimentoRepository;
import br.com.controlemedicamentos.usuario.Usuario;
import br.com.controlemedicamentos.usuario.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

import static org.springframework.http.HttpStatus.UNAUTHORIZED;

/** Direitos do titular dos dados (LGPD): baixar uma cópia de tudo e apagar a conta. */
@Service
public class PrivacidadeService {

    private static final Logger log = LoggerFactory.getLogger(PrivacidadeService.class);

    private final UsuarioRepository usuarios;
    private final ConsentimentoRepository consentimentos;
    private final VinculoCuidadoRepository vinculos;
    private final PacienteRepository pacientes;
    private final MedicamentoRepository medicamentos;
    private final EstoqueRepository estoques;
    private final MovimentacaoEstoqueRepository movimentacoes;
    private final PosologiaRepository posologias;
    private final DoseRepository doses;
    private final NotificacaoRepository notificacoes;
    private final PasswordEncoder senhas;
    private final Clock relogio;

    public PrivacidadeService(UsuarioRepository usuarios, ConsentimentoRepository consentimentos,
                              VinculoCuidadoRepository vinculos, PacienteRepository pacientes,
                              MedicamentoRepository medicamentos, EstoqueRepository estoques,
                              MovimentacaoEstoqueRepository movimentacoes, PosologiaRepository posologias,
                              DoseRepository doses, NotificacaoRepository notificacoes,
                              PasswordEncoder senhas, Clock relogio) {
        this.usuarios = usuarios;
        this.consentimentos = consentimentos;
        this.vinculos = vinculos;
        this.pacientes = pacientes;
        this.medicamentos = medicamentos;
        this.estoques = estoques;
        this.movimentacoes = movimentacoes;
        this.posologias = posologias;
        this.doses = doses;
        this.notificacoes = notificacoes;
        this.senhas = senhas;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public MeusDados exportar(UUID usuarioId) {
        Usuario u = usuarioAtivo(usuarioId);

        var conta = new MeusDados.Conta(u.getId(), u.getNome(), u.getEmail(), u.getTelefone(),
                u.getFusoHorario().getId(), u.getCriadoEm());

        var consentimentosDados = consentimentos.findByUsuarioIdOrderByAceitoEm(usuarioId).stream()
                .map(c -> new MeusDados.ConsentimentoDado(c.getTipo().name(), c.getVersaoTermo(),
                        c.getAceitoEm(), c.getRevogadoEm()))
                .toList();

        var vinculosDados = vinculos.findByUsuarioIdOrderByCriadoEm(usuarioId).stream()
                .map(v -> new MeusDados.VinculoDado(v.getPaciente().getId(), v.getPaciente().getNome(),
                        v.getPapel().name(), v.getStatus().name(), v.isPodeEditar(), v.isPodeRegistrarDose(),
                        v.isRecebeAlertas(), v.getCriadoEm(), v.getAceitoEm(), v.getRevogadoEm()))
                .toList();

        var pacientesDados = pacientes.findAllById(pacientes.findIdsSobResponsabilidadeDe(usuarioId)).stream()
                .map(this::paciente)
                .toList();

        var avisos = notificacoes.findByDestinatarioIdOrderByCriadaEm(usuarioId).stream()
                .map(n -> new MeusDados.NotificacaoDado(n.getTipo().name(), n.getCanal().name(),
                        n.getStatus().name(), n.getCriadaEm(), n.getEnviadaEm()))
                .toList();

        return new MeusDados(relogio.instant(), conta, consentimentosDados, vinculosDados, pacientesDados, avisos);
    }

    /**
     * Apaga a conta de vez. Junto vão os pacientes de quem o usuário é o RESPONSÁVEL, com
     * tudo deles (inclusive para os outros cuidadores desses pacientes). Dos registros que
     * ficam em pacientes de outros responsáveis (doses que ele marcou, estoque que ele lançou),
     * sai só o nome dele: o ON DELETE SET NULL limpa a referência.
     */
    @Transactional
    public void excluirConta(UUID usuarioId, String senha) {
        Usuario u = usuarioAtivo(usuarioId);
        if (senha == null || !senhas.matches(senha, u.getSenhaHash())) {
            throw new AcessoNegadoException("Senha incorreta");
        }

        List<UUID> seusPacientes = pacientes.findIdsSobResponsabilidadeDe(usuarioId);
        if (!seusPacientes.isEmpty()) {
            pacientes.excluirComTudo(seusPacientes);
        }
        usuarios.excluir(usuarioId);
        log.info("Conta {} excluída a pedido do titular ({} paciente(s) apagado(s))", usuarioId, seusPacientes.size());
    }

    private Usuario usuarioAtivo(UUID usuarioId) {
        return usuarios.findById(usuarioId)
                .filter(Usuario::isAtivo)
                .orElseThrow(() -> new ResponseStatusException(UNAUTHORIZED));
    }

    private MeusDados.PacienteDado paciente(Paciente p) {
        var meds = medicamentos.findByPacienteIdOrderByNome(p.getId()).stream()
                .map(this::medicamento)
                .toList();
        var dosesDados = doses.findTodasDoPaciente(p.getId()).stream()
                .map(PrivacidadeService::dose)
                .toList();
        return new MeusDados.PacienteDado(p.getId(), p.getNome(), p.getDataNascimento(), p.getObservacoes(),
                p.getFusoHorario().getId(), meds, dosesDados);
    }

    private MeusDados.MedicamentoDado medicamento(Medicamento m) {
        BigDecimal estoque = estoques.findById(m.getId()).map(e -> e.getQuantidade()).orElse(null);
        var posologiasDados = posologias.findByMedicamentoIdOrderByAtivaDescDataInicioDesc(m.getId()).stream()
                .map(p -> PosologiaResponse.de(p, List.of()))
                .toList();
        var movs = movimentacoes.findByEstoqueMedicamentoIdOrderByCriadoEmDesc(m.getId()).stream()
                .map(mv -> new MeusDados.MovimentacaoDado(mv.getTipo().name(), mv.getQuantidade(),
                        mv.getObservacao(), mv.getCriadoEm()))
                .toList();
        return new MeusDados.MedicamentoDado(m.getId(), m.getNome(), m.getPrincipioAtivo(), m.getConcentracao(),
                m.getFormaFarmaceutica(), m.getUnidade().name(), m.getInstrucoes(), m.isAtivo(),
                estoque, posologiasDados, movs);
    }

    private static MeusDados.DoseDado dose(Dose d) {
        return new MeusDados.DoseDado(d.getPosologia().getMedicamento().getNome(), d.getAgendadaPara(),
                d.getQuantidade(), d.getStatus().name(), d.getTomadaEm(), d.getRegistradaEm(), d.getObservacao());
    }
}
