import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';
import { authInterceptor } from './auth.interceptor';
import { TokenStore } from './token.store';

describe('authInterceptor', () => {
  let http: HttpTestingController;
  let cliente: HttpClient;
  let store: TokenStore;
  let navegar: ReturnType<typeof vi.spyOn>;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        provideRouter([]),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    cliente = TestBed.inject(HttpClient);
    store = TestBed.inject(TokenStore);
    navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
  });

  it('coloca o token em toda chamada (o "Authorize" do Swagger, automático)', () => {
    store.salvar('t1');
    cliente.get('/api/pacientes').subscribe();
    expect(http.expectOne('/api/pacientes').request.headers.get('Authorization')).toBe('Bearer t1');
  });

  it('sem token, não manda o header', () => {
    cliente.get('/api/pacientes').subscribe();
    expect(http.expectOne('/api/pacientes').request.headers.has('Authorization')).toBe(false);
  });

  it('token vencido (401): apaga o token e volta para /entrar', () => {
    store.salvar('vencido');
    let erro: unknown;
    cliente.get('/api/pacientes').subscribe({ error: (e) => (erro = e) });

    http.expectOne('/api/pacientes').flush({ detail: 'x' }, { status: 401, statusText: 'Unauthorized' });

    expect(store.logado()).toBe(false);
    expect(navegar).toHaveBeenCalledWith('/entrar');
    expect(erro).toBeTruthy();
  });

  it('401 no login (senha errada) não navega: o erro vai para a tela', () => {
    let erro: unknown;
    cliente.post('/api/auth/login', {}).subscribe({ error: (e) => (erro = e) });

    http.expectOne('/api/auth/login').flush({ detail: 'E-mail ou senha inválidos' }, { status: 401, statusText: 'Unauthorized' });

    expect(navegar).not.toHaveBeenCalled();
    expect(erro).toBeTruthy();
  });
});
