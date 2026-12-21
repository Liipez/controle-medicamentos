import { computed, Injectable, signal } from '@angular/core';

const CHAVE = 'cm.token';

/**
 * Guarda o token do login.
 * Fica no navegador (localStorage) para a pessoa não ter que entrar de novo toda vez que abre o app.
 * O token vale 8 horas; depois disso a API responde 401 e o interceptor manda para "Entrar".
 */
@Injectable({ providedIn: 'root' })
export class TokenStore {
  private readonly valor = signal<string | null>(ler());

  readonly token = this.valor.asReadonly();
  readonly logado = computed(() => this.valor() !== null);

  salvar(token: string): void {
    this.valor.set(token);
    try {
      localStorage.setItem(CHAVE, token);
    } catch {
      // navegador sem armazenamento (ex.: aba anônima bloqueada): segue só na memória
    }
  }

  apagar(): void {
    this.valor.set(null);
    try {
      localStorage.removeItem(CHAVE);
    } catch {
      // idem
    }
  }
}

function ler(): string | null {
  try {
    return localStorage.getItem(CHAVE);
  } catch {
    return null;
  }
}
