package br.com.controlemedicamentos.dose;

import java.math.BigDecimal;

/**
 * Resultado de marcar uma dose.
 *
 * @param estoqueRestante saldo depois da baixa (nulo se o remédio não tem estoque)
 * @param aviso           mensagem para mostrar na tela, ex.: estoque não deu para baixar
 */
public record RegistroDoseResponse(DoseResponse dose, BigDecimal estoqueRestante, String aviso) {
}
