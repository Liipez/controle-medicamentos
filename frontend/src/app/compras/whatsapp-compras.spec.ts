import { ComprasPaciente } from '../core/api';
import { textoWhatsApp } from './whatsapp-compras';

function item(nome: string, unidade: 'COMPRIMIDO' | 'CAPSULA', diasRestantes: number, comprar: number) {
  return { medicamentoId: nome, nome, unidade, estoque: 3, diasRestantes, comprar, podeEditar: true };
}

describe('textoWhatsApp', () => {
  it('monta a lista por paciente', () => {
    const lista: ComprasPaciente[] = [
      { pacienteId: 'p1', paciente: 'Dona Maria', itens: [item('Losartana 50 mg', 'COMPRIMIDO', 3, 60)] },
      { pacienteId: 'p2', paciente: 'Felipe', itens: [item('Vitamina D', 'CAPSULA', 0, 30)] },
    ];

    expect(textoWhatsApp(lista)).toBe(
      'Lista de remédios para comprar:\n\n' +
        'Dona Maria\n- Losartana 50 mg: 60 comprimidos (acaba em 3 dias)\n\n' +
        'Felipe\n- Vitamina D: 30 cápsulas (acabou)',
    );
  });

  it('1 dia vira "acaba amanhã"', () => {
    const lista = [{ pacienteId: 'p1', paciente: 'Zeca', itens: [item('Insulina', 'COMPRIMIDO', 1, 1)] }];
    expect(textoWhatsApp(lista)).toContain('- Insulina: 1 comprimido (acaba amanhã)');
  });
});
