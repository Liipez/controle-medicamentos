import { diasTexto, quantidadeTexto } from './unidades';

describe('quantidadeTexto', () => {
  it('usa o singular para 1 e o plural para o resto', () => {
    expect(quantidadeTexto(1, 'COMPRIMIDO')).toBe('1 comprimido');
    expect(quantidadeTexto(0, 'CAPSULA')).toBe('0 cápsulas');
  });

  it('escreve decimais com vírgula', () => {
    expect(quantidadeTexto(12.5, 'ML')).toBe('12,5 ml');
  });
});

describe('diasTexto', () => {
  it('explica quantos dias o estoque ainda dá', () => {
    expect(diasTexto(null)).toBe('sem receita ainda');
    expect(diasTexto(0)).toBe('acaba hoje');
    expect(diasTexto(1)).toBe('dá 1 dia');
    expect(diasTexto(5)).toBe('dá 5 dias');
  });
});
