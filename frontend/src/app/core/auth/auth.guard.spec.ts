import { TestBed } from '@angular/core/testing';
import { provideRouter, Router, UrlTree } from '@angular/router';
import { logadoGuard, visitanteGuard } from './auth.guard';
import { TokenStore } from './token.store';

describe('guards', () => {
  const rodar = (guard: typeof logadoGuard) =>
    TestBed.runInInjectionContext(() => guard({} as never, {} as never));

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({ providers: [provideRouter([])] });
  });

  it('logadoGuard sem token manda para /entrar', () => {
    const r = rodar(logadoGuard) as UrlTree;
    expect(TestBed.inject(Router).serializeUrl(r)).toBe('/entrar');
  });

  it('logadoGuard com token deixa passar', () => {
    TestBed.inject(TokenStore).salvar('t1');
    expect(rodar(logadoGuard)).toBe(true);
  });

  it('visitanteGuard com token manda para /hoje', () => {
    TestBed.inject(TokenStore).salvar('t1');
    const r = rodar(visitanteGuard) as UrlTree;
    expect(TestBed.inject(Router).serializeUrl(r)).toBe('/hoje');
  });

  it('visitanteGuard sem token deixa passar', () => {
    expect(rodar(visitanteGuard)).toBe(true);
  });
});
