package br.com.controlemedicamentos.relatorio;

import java.time.YearMonth;
import java.util.List;

/**
 * Um mês do calendário: a adesão de cada dia (a mesma conta do Painel).
 *
 * @param primeiroMes até onde dá para voltar (o mês do primeiro remédio cadastrado)
 * @param mesAtual    até onde dá para avançar
 */
public record CalendarioResponse(YearMonth mes, YearMonth primeiroMes, YearMonth mesAtual, List<PainelResponse.Dia> dias) {
}
