import { TestBed } from '@angular/core/testing';
import { SwRegistrationOptions } from '@angular/service-worker';
import { appConfig } from './app.config';

describe('appConfig', () => {
  it('registra o service worker do app instalável (desligado no modo de desenvolvimento)', () => {
    TestBed.configureTestingModule({ providers: appConfig.providers });

    const opcoes = TestBed.inject(SwRegistrationOptions);
    expect(opcoes.enabled).toBe(false); // nos testes, como no ng serve
    expect(opcoes.registrationStrategy).toBe('registerWhenStable:30000');
  });
});
