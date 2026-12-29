package br.com.controlemedicamentos.compras;

import br.com.controlemedicamentos.medicamento.UnidadeMedida;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** O que comprar para um paciente. */
public record ComprasResponse(UUID pacienteId, String paciente, List<Item> itens) {

    /**
     * @param nome      nome + concentração
     * @param comprar   quanto falta para 30 dias de uso, arredondado para cima
     * @param podeEditar quem pede pode lançar o "Comprei" deste remédio
     */
    public record Item(UUID medicamentoId, String nome, UnidadeMedida unidade, BigDecimal estoque,
                       long diasRestantes, BigDecimal comprar, boolean podeEditar) {
    }
}
