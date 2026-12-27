import { horaCurta, Posologia, UnidadeMedida } from '../core/api';
import { quantidadeTexto } from './unidades';

/** "1 comprimido às 08:00 e 20:00" ou "1 comprimido a cada 8 horas, começando às 06:00" */
export function receitaTexto(p: Posologia, unidade: UnidadeMedida): string {
  const quanto = quantidadeTexto(p.quantidadePorDose, unidade);
  if (p.tipo === 'INTERVALO') {
    return `${quanto} a cada ${p.intervaloHoras} horas, começando às ${horaCurta(p.horarioInicio ?? '')}`;
  }
  const horas = p.horarios.map(horaCurta);
  const lista = horas.length > 1 ? `${horas.slice(0, -1).join(', ')} e ${horas[horas.length - 1]}` : horas[0];
  return `${quanto} às ${lista}`;
}

/** "2026-12-21T18:00:00-03:00" → "21/12 18:00" (lido do texto, no fuso do paciente). */
export function diaEHora(iso: string): string {
  const [data, resto] = iso.split('T');
  const [, mes, dia] = data.split('-');
  return `${dia}/${mes} ${resto.substring(0, 5)}`;
}
