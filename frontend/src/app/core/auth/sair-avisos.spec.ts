import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';
import { SwPush } from '@angular/service-worker';
import { BehaviorSubject } from 'rxjs';
import { AuthService } from './auth.service';
import { authInterceptor } from './auth.interceptor';
import { TokenStore } from './token.store';
import { NAVEGADOR } from '../../conta/avisos-celular.service';

/** Com o serviço de avisos de verdade: o pedido para desligar sai ainda com o token. */
describe('Sair com avisos ligados neste celular', () => {
  it('manda o DELETE da inscrição com o token de quem está saindo', () => {
    const inscricao = { endpoint: 'https://fcm.googleapis.com/fcm/send/abc' } as unknown as PushSubscription;
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        provideRouter([]),
        {
          provide: SwPush,
          useValue: { isEnabled: true, subscription: new BehaviorSubject(inscricao), unsubscribe: vi.fn() },
        },
        { provide: NAVEGADOR, useValue: { ehIphone: () => false, instalado: () => false, permissao: () => 'granted' } },
      ],
    });
    vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    TestBed.inject(TokenStore).salvar('token-de-quem-sai');

    TestBed.inject(AuthService).sair();

    const req = TestBed.inject(HttpTestingController).expectOne('/api/push/inscricoes');
    expect(req.request.method).toBe('DELETE');
    expect(req.request.body).toEqual({ endpoint: 'https://fcm.googleapis.com/fcm/send/abc' });
    expect(req.request.headers.get('Authorization')).toBe('Bearer token-de-quem-sai');
    expect(TestBed.inject(TokenStore).logado()).toBe(false);
  });
});
