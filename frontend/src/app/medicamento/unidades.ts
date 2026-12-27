import { UnidadeMedida } from '../core/api';

/** Como cada unidade aparece na tela: uma ou várias. */
export const UNIDADES: Record<UnidadeMedida, { uma: string; varias: string }> = {
  COMPRIMIDO: { uma: 'comprimido', varias: 'comprimidos' },
  CAPSULA: { uma: 'cápsula', varias: 'cápsulas' },
  ML: { uma: 'ml', varias: 'ml' },
  GOTA: { uma: 'gota', varias: 'gotas' },
  APLICACAO: { uma: 'aplicação', varias: 'aplicações' },
  SACHE: { uma: 'sachê', varias: 'sachês' },
  UNIDADE: { uma: 'unidade', varias: 'unidades' },
};

/** (8, 'COMPRIMIDO') → "8 comprimidos"; (12.5, 'ML') → "12,5 ml" */
export function quantidadeTexto(quantidade: number, unidade: UnidadeMedida): string {
  const nome = Math.abs(quantidade) === 1 ? UNIDADES[unidade].uma : UNIDADES[unidade].varias;
  return `${quantidade.toLocaleString('pt-BR')} ${nome}`;
}

/** null → "sem receita ainda"; 0 → "acaba hoje"; 1 → "dá 1 dia"; 5 → "dá 5 dias" */
export function diasTexto(dias: number | null): string {
  if (dias === null) {
    return 'sem receita ainda';
  }
  if (dias === 0) {
    return 'acaba hoje';
  }
  return dias === 1 ? 'dá 1 dia' : `dá ${dias} dias`;
}
