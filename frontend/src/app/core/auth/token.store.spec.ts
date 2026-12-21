import { TestBed } from '@angular/core/testing';
import { TokenStore } from './token.store';

describe('TokenStore', () => {
  beforeEach(() => localStorage.clear());

  it('salvar() deixa logado e grava no navegador', () => {
    const store = TestBed.inject(TokenStore);
    store.salvar('abc');
    expect(store.logado()).toBe(true);
    expect(store.token()).toBe('abc');
    expect(localStorage.getItem('cm.token')).toBe('abc');
  });

  it('apagar() desloga', () => {
    const store = TestBed.inject(TokenStore);
    store.salvar('abc');
    store.apagar();
    expect(store.logado()).toBe(false);
    expect(localStorage.getItem('cm.token')).toBeNull();
  });

  it('ao abrir o app, lê o token que já estava salvo', () => {
    localStorage.setItem('cm.token', 'salvo-antes');
    const store = TestBed.inject(TokenStore);
    expect(store.token()).toBe('salvo-antes');
  });
});
