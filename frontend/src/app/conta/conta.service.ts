import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { TokenResponse, Usuario } from '../core/api';
import { TokenStore } from '../core/auth/token.store';

export interface AlterarDados {
  nome: string;
  email: string;
  /** Só é pedida quando o e-mail muda. */
  senhaAtual: string | null;
}

/** Minha conta e a recuperação de senha. */
@Injectable({ providedIn: 'root' })
export class ContaService {
  private readonly http = inject(HttpClient);
  private readonly tokens = inject(TokenStore);

  alterarDados(dados: AlterarDados): Observable<Usuario> {
    return this.http.put<Usuario>('/api/usuarios/me', dados);
  }

  /** A API devolve um token novo (os outros aparelhos são desconectados); este aparelho continua logado. */
  trocarSenha(senhaAtual: string, novaSenha: string): Observable<TokenResponse> {
    return this.http
      .put<TokenResponse>('/api/usuarios/me/senha', { senhaAtual, novaSenha })
      .pipe(tap((r) => this.tokens.salvar(r.accessToken)));
  }

  /** Tudo o que o app guarda sobre a pessoa (LGPD), num arquivo JSON. */
  baixarDados(): Observable<Blob> {
    return this.http.get('/api/usuarios/me/dados', { responseType: 'blob' });
  }

  excluir(senha: string): Observable<void> {
    return this.http.delete<void>('/api/usuarios/me', { body: { senha } });
  }

  esqueci(email: string): Observable<void> {
    return this.http.post<void>('/api/auth/esqueci-senha', { email });
  }

  redefinir(token: string, novaSenha: string): Observable<void> {
    return this.http.post<void>('/api/auth/redefinir-senha', { token, novaSenha });
  }
}
