import { HttpErrorResponse } from '@angular/common/http';
import { FormControl, FormGroup } from '@angular/forms';
import { aplicarErrosNoFormulario, lerProblema } from './problema';

const erro = (status: number, corpo: unknown) => new HttpErrorResponse({ status, error: corpo });

describe('lerProblema', () => {
  it('usa a mensagem (detail) que o back-end mandou', () => {
    const p = lerProblema(erro(422, { detail: 'Escolha entre 1 e 90 dias' }));
    expect(p.mensagem).toBe('Escolha entre 1 e 90 dias');
    expect(p.campos).toEqual({});
  });

  it('traz os erros de cada campo (400)', () => {
    const p = lerProblema(erro(400, { detail: 'Corrija os campos indicados', campos: { nome: 'não deve estar em branco' } }));
    expect(p.mensagem).toBe('Corrija os campos indicados');
    expect(p.campos).toEqual({ nome: 'não deve estar em branco' });
  });

  it('sem conexão (status 0)', () => {
    expect(lerProblema(erro(0, null)).mensagem).toBe('Sem conexão com o servidor. Verifique sua internet.');
  });

  it('qualquer outra coisa sem detail', () => {
    expect(lerProblema(erro(500, 'html de erro')).mensagem).toBe('Algo deu errado. Tente de novo.');
    expect(lerProblema(new Error('x')).mensagem).toBe('Algo deu errado. Tente de novo.');
  });
});

describe('aplicarErrosNoFormulario', () => {
  it('marca o campo com a mensagem do servidor', () => {
    const form = new FormGroup({ nome: new FormControl('') });
    aplicarErrosNoFormulario(form, { nome: 'não deve estar em branco', campoQueNaoExiste: 'x' });
    expect(form.get('nome')?.errors).toEqual({ servidor: 'não deve estar em branco' });
  });
});
