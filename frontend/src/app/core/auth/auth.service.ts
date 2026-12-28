import { HttpClient } from '@angular/common/http';
import { Injectable, Injector, inject } from '@angular/core';
import { Router } from '@angular/router';
import { map, Observable, tap } from 'rxjs';
import { TokenResponse, Usuario } from '../api';
import { AvisosCelularService } from '../../conta/avisos-celular.service';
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
  private readonly injector = inject(Injector);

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

  /**
   * Antes de apagar o token, desliga os avisos deste aparelho: num celular ou tablet da casa,
   * quem entrar depois não pode receber os lembretes (com remédio e nome) da conta que saiu.
   * Se falhar (sem rede), sai do mesmo jeito.
   */
  sair(): void {
    // Buscado só aqui: as telas que não saem não precisam do service worker.
    void this.injector
      .get(AvisosCelularService)
      .desligar()
      .catch(() => undefined);
    this.tokens.apagar();
    this.router.navigateByUrl('/entrar');
  }

  eu(): Observable<Usuario> {
    return this.http.get<Usuario>('/api/usuarios/me');
  }
}
