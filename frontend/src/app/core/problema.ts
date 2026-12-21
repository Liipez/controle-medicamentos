import { HttpErrorResponse } from '@angular/common/http';
import { FormGroup } from '@angular/forms';

/** O que a tela precisa saber de um erro da API. */
export interface Problema {
  mensagem: string;
  /** Erro por campo do formulário (vem quando a API responde 400). */
  campos: Record<string, string>;
}

/**
 * Lê o erro no formato do back-end (ProblemDetail, feito pelo TratadorDeErros.java):
 * { "detail": "mensagem em português", "campos": { "nome": "..." } }
 */
export function lerProblema(erro: unknown): Problema {
  if (erro instanceof HttpErrorResponse) {
    if (erro.status === 0) {
      return { mensagem: 'Sem conexão com o servidor. Verifique sua internet.', campos: {} };
    }
    const corpo = erro.error;
    if (corpo && typeof corpo === 'object' && typeof corpo.detail === 'string') {
      return { mensagem: corpo.detail, campos: corpo.campos ?? {} };
    }
  }
  return { mensagem: 'Algo deu errado. Tente de novo.', campos: {} };
}

/** Mostra cada erro da API embaixo do campo certo (use <mat-error> com form.get('x')?.errors?.['servidor']). */
export function aplicarErrosNoFormulario(form: FormGroup, campos: Record<string, string>): void {
  for (const [nome, mensagem] of Object.entries(campos)) {
    form.get(nome)?.setErrors({ servidor: mensagem });
  }
}
