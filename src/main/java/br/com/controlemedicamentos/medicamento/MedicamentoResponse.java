package br.com.controlemedicamentos.medicamento;

import java.math.BigDecimal;
import java.util.UUID;

public record MedicamentoResponse(
        UUID id,
        UUID pacienteId,
        String nome,
        UnidadeMedida unidade,
        String principioAtivo,
        String concentracao,
        String formaFarmaceutica,
        String instrucoes,
        boolean ativo,
        /** Quanto tem agora. */
        BigDecimal estoque,
        /** Quantos dias ainda dá, no ritmo das receitas ativas. Nulo se não há receita ativa. */
        Long diasRestantes,
        /** Verdadeiro quando diasRestantes ≤ dias para aviso (o mesmo critério do e-mail). */
        boolean estoqueBaixo
) {

    public static MedicamentoResponse de(Medicamento m, Estoque e, Long diasRestantes) {
        BigDecimal saldo = e == null ? BigDecimal.ZERO : e.getQuantidade();
        boolean baixo = e != null && diasRestantes != null && diasRestantes <= e.getDiasParaAviso();
        return new MedicamentoResponse(m.getId(), m.getPaciente().getId(), m.getNome(), m.getUnidade(),
                m.getPrincipioAtivo(), m.getConcentracao(), m.getFormaFarmaceutica(), m.getInstrucoes(),
                m.isAtivo(), saldo, diasRestantes, baixo);
    }
}
