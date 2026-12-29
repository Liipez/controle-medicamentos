package br.com.controlemedicamentos.notificacao;

import br.com.controlemedicamentos.medicamento.Estoque;
import br.com.controlemedicamentos.medicamento.EstoqueRepository;
import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.posologia.ConsumoDiario;
import br.com.controlemedicamentos.posologia.PosologiaRepository;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;

/** Saldo e "quantos dias ainda dá" de um medicamento. */
@Component
public class ConsultaEstoque {

    private final EstoqueRepository estoques;
    private final PosologiaRepository posologias;
    private final Clock relogio;

    public ConsultaEstoque(EstoqueRepository estoques, PosologiaRepository posologias, Clock relogio) {
        this.estoques = estoques;
        this.posologias = posologias;
        this.relogio = relogio;
    }

    public Estoque estoqueDe(Medicamento med) {
        return estoques.findById(med.getId()).orElse(null);
    }

    /** Vazio se não há estoque cadastrado ou nenhuma posologia ativa (consumo zero). */
    public Optional<Long> diasRestantes(Medicamento med) {
        Estoque estoque = estoqueDe(med);
        if (estoque == null) {
            return Optional.empty();
        }
        return consumo(med).diasRestantes(estoque.getQuantidade());
    }

    /** Quanto o paciente gasta por dia deste remédio, pelas receitas em uso hoje. */
    public ConsumoDiario consumo(Medicamento med) {
        LocalDate hoje = LocalDate.ofInstant(relogio.instant(), med.getPaciente().getFusoHorario());
        return ConsumoDiario.de(posologias.findByMedicamentoIdAndAtivaTrue(med.getId()), hoje);
    }
}
