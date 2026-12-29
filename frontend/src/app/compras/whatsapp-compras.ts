import { ComprasPaciente } from '../core/api';
import { quantidadeTexto } from '../medicamento/unidades';

/** 0 → "acabou"; 1 → "acaba amanhã"; 3 → "acaba em 3 dias" */
export function quandoAcaba(dias: number): string {
  if (dias <= 0) {
    return 'acabou';
  }
  return dias === 1 ? 'acaba amanhã' : `acaba em ${dias} dias`;
}

/** O texto que vai para o WhatsApp: um bloco por paciente, uma linha por remédio. */
export function textoWhatsApp(lista: ComprasPaciente[]): string {
  const blocos = lista.map(
    (p) =>
      p.paciente +
      '\n' +
      p.itens
        .map((i) => `- ${i.nome}: ${quantidadeTexto(i.comprar, i.unidade)} (${quandoAcaba(i.diasRestantes)})`)
        .join('\n'),
  );
  return ['Lista de remédios para comprar:', ...blocos].join('\n\n');
}
