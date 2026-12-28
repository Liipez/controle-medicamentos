import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { SwPush } from '@angular/service-worker';
import { BehaviorSubject } from 'rxjs';
import { AvisosCelularService, NAVEGADOR, Navegador } from './avisos-celular.service';

describe('AvisosCelularService', () => {
  let http: HttpTestingController;
  let inscricaoAtual: BehaviorSubject<PushSubscription | null>;
  const sw = { isEnabled: true, subscription: null as unknown, requestSubscription: vi.fn(), unsubscribe: vi.fn() };
  const INSCRICAO = {
    endpoint: 'https://fcm.googleapis.com/fcm/send/abc',
    toJSON: () => ({ endpoint: 'https://fcm.googleapis.com/fcm/send/abc', keys: { p256dh: 'P', auth: 'A' } }),
  } as unknown as PushSubscription;

  function criar(navegador: Partial<Navegador> = {}, ativo = true): AvisosCelularService {
    inscricaoAtual = new BehaviorSubject<PushSubscription | null>(null);
    sw.isEnabled = ativo;
    sw.subscription = inscricaoAtual;
    sw.requestSubscription.mockReset();
    sw.unsubscribe.mockReset();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: SwPush, useValue: sw },
        {
          provide: NAVEGADOR,
          useValue: { ehIphone: () => false, instalado: () => false, permissao: () => 'default', ...navegador },
        },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    return TestBed.inject(AvisosCelularService);
  }

  it('sem service worker: este navegador não recebe avisos', () => {
    expect(criar({}, false).situacao()).toBe('sem-suporte');
  });

  it('no iPhone sem o app instalado: pede para instalar primeiro', () => {
    expect(criar({ ehIphone: () => true, instalado: () => false }, false).situacao()).toBe('instalar-no-iphone');
  });

  it('no iPhone com o app instalado: pode ligar', () => {
    expect(criar({ ehIphone: () => true, instalado: () => true }).situacao()).toBe('desligado');
  });

  it('permissão negada: bloqueado', () => {
    expect(criar({ permissao: () => 'denied' }).situacao()).toBe('bloqueado');
  });

  it('já inscrito neste aparelho: ligado', () => {
    const s = criar();
    inscricaoAtual.next(INSCRICAO);
    expect(s.situacao()).toBe('ligado');
  });

  it('ligar busca a chave, pede a permissão e manda a inscrição para a API', async () => {
    const s = criar();
    sw.requestSubscription.mockImplementation(async () => {
      inscricaoAtual.next(INSCRICAO);
      return INSCRICAO;
    });

    const ligando = s.ligar();
    http.expectOne('/api/push/chave-publica').flush({ chave: 'CHAVE' });
    await vi.waitFor(() => expect(sw.requestSubscription).toHaveBeenCalledWith({ serverPublicKey: 'CHAVE' }));
    const req = await vi.waitFor(() => http.expectOne('/api/push/inscricoes'));
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ endpoint: 'https://fcm.googleapis.com/fcm/send/abc', keys: { p256dh: 'P', auth: 'A' } });
    req.flush(null, { status: 204, statusText: 'No Content' });
    await ligando;

    expect(s.situacao()).toBe('ligado');
  });

  it('servidor sem avisos ligados: explica', async () => {
    const s = criar();

    const ligando = s.ligar();
    http.expectOne('/api/push/chave-publica').flush({ detail: 'x' }, { status: 404, statusText: 'Not Found' });

    await expect(ligando).rejects.toThrow('Os avisos no celular ainda não estão ligados no servidor.');
    expect(sw.requestSubscription).not.toHaveBeenCalled();
  });

  it('a pessoa nega a permissão: bloqueado', async () => {
    let permissao: NotificationPermission = 'default';
    const s = criar({ permissao: () => permissao });
    sw.requestSubscription.mockImplementation(async () => {
      permissao = 'denied';
      throw new Error('Permission denied');
    });

    const ligando = s.ligar();
    http.expectOne('/api/push/chave-publica').flush({ chave: 'CHAVE' });

    await expect(ligando).rejects.toThrow('Os avisos estão bloqueados nas configurações do navegador.');
    expect(s.situacao()).toBe('bloqueado');
  });

  it('desligar apaga na API e no aparelho', async () => {
    const s = criar();
    inscricaoAtual.next(INSCRICAO);
    sw.unsubscribe.mockImplementation(async () => inscricaoAtual.next(null));

    const desligando = s.desligar();
    const req = await vi.waitFor(() => http.expectOne('/api/push/inscricoes'));
    expect(req.request.method).toBe('DELETE');
    expect(req.request.body).toEqual({ endpoint: 'https://fcm.googleapis.com/fcm/send/abc' });
    req.flush(null, { status: 204, statusText: 'No Content' });
    await desligando;

    expect(sw.unsubscribe).toHaveBeenCalled();
    expect(s.situacao()).toBe('desligado');
  });
});
