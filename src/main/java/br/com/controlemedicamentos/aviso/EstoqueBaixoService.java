package br.com.controlemedicamentos.aviso;

import br.com.controlemedicamentos.medicamento.Estoque;
import br.com.controlemedicamentos.medicamento.EstoqueRepository;
import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.notificacao.NotificacaoService;
import br.com.controlemedicamentos.paciente.StatusVinculo;
import br.com.controlemedicamentos.paciente.VinculoCuidado;
import br.com.controlemedicamentos.paciente.VinculoCuidadoRepository;
import br.com.controlemedicamentos.posologia.ConsumoDiario;
import br.com.controlemedicamentos.posologia.PosologiaRepository;
import br.com.controlemedicamentos.usuario.Usuario;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * "Restam 5 dias de remédio": compara o saldo com o consumo diário das
 * posologias ativas e avisa a família quando os dias restantes chegam ao
 * limite configurado no estoque (padrão: 5 dias). No máximo um aviso por dia.
 */
@Service
public class EstoqueBaixoService {

    private final EstoqueRepository estoques;
    private final PosologiaRepository posologias;
    private final VinculoCuidadoRepository vinculos;
    private final NotificacaoService notificacoes;
    private final Clock relogio;

    public EstoqueBaixoService(EstoqueRepository estoques, PosologiaRepository posologias,
                               VinculoCuidadoRepository vinculos, NotificacaoService notificacoes, Clock relogio) {
        this.estoques = estoques;
        this.posologias = posologias;
        this.vinculos = vinculos;
        this.notificacoes = notificacoes;
        this.relogio = relogio;
    }

    /** @return quantos avisos foram reservados */
    @Transactional
    public int verificar() {
        int total = 0;
        for (Estoque estoque : estoques.findDeMedicamentosAtivos()) {
            Medicamento med = estoque.getMedicamento();
            LocalDate hoje = LocalDate.ofInstant(relogio.instant(), med.getPaciente().getFusoHorario());

            Optional<Long> dias = ConsumoDiario.de(posologias.findByMedicamentoIdAndAtivaTrue(med.getId()), hoje)
                    .diasRestantes(estoque.getQuantidade());

            if (dias.isPresent() && dias.get() <= estoque.getDiasParaAviso()) {
                List<Usuario> familia = vinculos.findByPacienteIdAndStatusAndRecebeAlertasTrue(
                                med.getPaciente().getId(), StatusVinculo.ATIVO)
                        .stream().map(VinculoCuidado::getUsuario).toList();
                total += notificacoes.notificarEstoqueBaixo(med, familia, hoje);
            }
        }
        return total;
    }
}
