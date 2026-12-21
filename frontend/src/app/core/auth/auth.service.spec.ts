import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';
import { AuthService } from './auth.service';
import { TokenStore } from './token.store';

describe('AuthService', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
  });

  it('entrar() manda e-mail e senha e guarda o token recebido', () => {
    TestBed.inject(AuthService).entrar('a@b.com', '12345678').subscribe();

    const req = http.expectOne('/api/auth/login');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ email: 'a@b.com', senha: '12345678' });
    req.flush({ accessToken: 't1', tokenType: 'Bearer', expiresIn: 28800 });

    expect(TestBed.inject(TokenStore).token()).toBe('t1');
  });

  it('cadastrar() também guarda o token', () => {
    TestBed.inject(AuthService)
      .cadastrar({
        nome: 'Ana',
        email: 'ana@b.com',
        senha: '12345678',
        aceitouTermosDeUso: true,
        aceitouTratamentoDadosSaude: true,
      })
      .subscribe();

    http.expectOne('/api/auth/cadastro').flush({ accessToken: 't2', tokenType: 'Bearer', expiresIn: 1 });
    expect(TestBed.inject(TokenStore).token()).toBe('t2');
  });

  it('sair() apaga o token e vai para /entrar', () => {
    const router = TestBed.inject(Router);
    const navegar = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    TestBed.inject(TokenStore).salvar('t1');

    TestBed.inject(AuthService).sair();

    expect(TestBed.inject(TokenStore).logado()).toBe(false);
    expect(navegar).toHaveBeenCalledWith('/entrar');
  });
});
