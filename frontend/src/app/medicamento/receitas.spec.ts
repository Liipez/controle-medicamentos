import { Posologia } from '../core/api';
import { diaEHora, receitaTexto } from './receitas';

function receita(campos: Partial<Posologia>): Posologia {
  return {
    id: 'r1', medicamentoId: 'm1', tipo: 'HORARIOS_FIXOS', quantidadePorDose: 1, intervaloHoras: null,
    horarioInicio: null, horarios: [], dataInicio: '2026-12-21', dataFim: null, fusoHorario: 'America/Sao_Paulo',
    toleranciaMinutos: 30, ativa: true, proximasDoses: [], ...campos,
  };
}

describe('receitaTexto', () => {
  it('descreve horários fixos', () => {
    expect(receitaTexto(receita({ horarios: ['08:00:00', '14:00:00', '20:00:00'] }), 'COMPRIMIDO')).toBe(
      '1 comprimido às 08:00, 14:00 e 20:00',
    );
    expect(receitaTexto(receita({ horarios: ['08:00'] }), 'COMPRIMIDO')).toBe('1 comprimido às 08:00');
  });

  it('descreve "de X em X horas"', () => {
    const r = receita({ tipo: 'INTERVALO', quantidadePorDose: 20, intervaloHoras: 8, horarioInicio: '06:00:00' });

    expect(receitaTexto(r, 'GOTA')).toBe('20 gotas a cada 8 horas, começando às 06:00');
  });
});

describe('diaEHora', () => {
  it('lê o dia e a hora direto do texto', () => {
    expect(diaEHora('2026-12-21T18:00:00-03:00')).toBe('21/12 18:00');
  });
});
