package br.com.controlemedicamentos.medicamento;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record EstoqueResponse(
        UUID medicamentoId,
        String medicamento,
        UnidadeMedida unidade,
        BigDecimal quantidade,
        int diasParaAviso,
        Long diasRestantes,
        boolean estoqueBaixo,
        /** As últimas movimentações, da mais nova para a mais antiga. */
        List<Movimentacao> historico
) {

    public record Movimentacao(TipoMovimentacao tipo, BigDecimal quantidade, String observacao,
                               String registradaPor, Instant em) {

        static Movimentacao de(MovimentacaoEstoque m) {
            return new Movimentacao(m.getTipo(), m.getQuantidade(), m.getObservacao(),
                    m.getUsuario() == null ? null : m.getUsuario().getNome(), m.getCriadoEm());
        }
    }
}
