import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Router } from '@angular/router';
import { map, Observable, tap } from 'rxjs';
import { TokenResponse, Usuario } from '../api';
import { TokenStore } from './token.store';

/** O mesmo corpo do POST /api/auth/cadastro (CadastroRequest.java). */
export interface CadastroRequest {
  nome: string;
  email: string;
  senha: string;
  aceitouTermosDeUso: boolean;
  aceitouTratamentoDadosSaude: boolean;
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly tokens = inject(TokenStore);
  private readonly router = inject(Router);

  entrar(email: string, senha: string): Observable<void> {
    return this.http.post<TokenResponse>('/api/auth/login', { email, senha }).pipe(
      tap((r) => this.tokens.salvar(r.accessToken)),
      map(() => undefined),
    );
  }

  cadastrar(dados: CadastroRequest): Observable<void> {
    return this.http.post<TokenResponse>('/api/auth/cadastro', dados).pipe(
      tap((r) => this.tokens.salvar(r.accessToken)),
      map(() => undefined),
    );
  }

  sair(): void {
    this.tokens.apagar();
    this.router.navigateByUrl('/entrar');
  }

  eu(): Observable<Usuario> {
    return this.http.get<Usuario>('/api/usuarios/me');
  }
}
