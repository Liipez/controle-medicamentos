import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TokenStore } from '../core/auth/token.store';
import { ContaService } from './conta.service';

describe('ContaService', () => {
  let conta: ContaService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    conta = TestBed.inject(ContaService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('alterarDados manda PUT /api/usuarios/me', () => {
    conta.alterarDados({ nome: 'Felipe', email: 'f@x.com', senhaAtual: 'senha123' }).subscribe();
    const req = http.expectOne('/api/usuarios/me');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ nome: 'Felipe', email: 'f@x.com', senhaAtual: 'senha123' });
    req.flush({});
  });

  it('trocarSenha guarda o token novo', () => {
    const tokens = TestBed.inject(TokenStore);
    conta.trocarSenha('velha-123', 'nova-senha-1').subscribe();
    const req = http.expectOne('/api/usuarios/me/senha');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ senhaAtual: 'velha-123', novaSenha: 'nova-senha-1' });
    req.flush({ accessToken: 'token-novo', tokenType: 'Bearer', expiresIn: 28800 });
    expect(tokens.token()).toBe('token-novo');
  });

  it('baixarDados pede os dados como arquivo', () => {
    conta.baixarDados().subscribe();
    const req = http.expectOne('/api/usuarios/me/dados');
    expect(req.request.responseType).toBe('blob');
    req.flush(new Blob(['{}']));
  });

  it('excluir manda DELETE com a senha', () => {
    conta.excluir('minha-senha').subscribe();
    const req = http.expectOne('/api/usuarios/me');
    expect(req.request.method).toBe('DELETE');
    expect(req.request.body).toEqual({ senha: 'minha-senha' });
    req.flush(null);
  });

  it('esqueci e redefinir chamam as rotas de senha', () => {
    conta.esqueci('a@b.com').subscribe();
    expect(http.expectOne('/api/auth/esqueci-senha').request.body).toEqual({ email: 'a@b.com' });
    conta.redefinir('tok', 'nova-senha-1').subscribe();
    expect(http.expectOne('/api/auth/redefinir-senha').request.body).toEqual({ token: 'tok', novaSenha: 'nova-senha-1' });
  });
});
