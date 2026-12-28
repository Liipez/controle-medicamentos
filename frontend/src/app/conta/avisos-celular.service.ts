import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { computed, inject, Injectable, InjectionToken, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { SwPush } from '@angular/service-worker';
import { firstValueFrom, of } from 'rxjs';

export type SituacaoAvisos = 'sem-suporte' | 'instalar-no-iphone' | 'desligado' | 'ligado' | 'bloqueado';

/** O que precisamos saber do navegador (separado para dar para testar). */
export interface Navegador {
  ehIphone(): boolean;
  /** Aberto pelo ícone da tela inicial (app instalado). */
  instalado(): boolean;
  permissao(): NotificationPermission | 'indisponivel';
}

export const NAVEGADOR = new InjectionToken<Navegador>('NAVEGADOR', {
  providedIn: 'root',
  factory: () => ({
    ehIphone: () =>
      /iPhone|iPad|iPod/.test(navigator.userAgent) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1),
    instalado: () =>
      window.matchMedia?.('(display-mode: standalone)').matches === true ||
      (navigator as Navigator & { standalone?: boolean }).standalone === true,
    permissao: () => (typeof Notification === 'undefined' ? 'indisponivel' : Notification.permission),
  }),
});

const SEM_SERVIDOR = 'Os avisos no celular ainda não estão ligados no servidor.';
const BLOQUEADO = 'Os avisos estão bloqueados nas configurações do navegador.';

/**
 * "Avisos neste celular": inscreve este aparelho no serviço de push do navegador e
 * manda a inscrição para a API, que passa a mandar os lembretes para cá também.
 */
@Injectable({ providedIn: 'root' })
export class AvisosCelularService {
  private readonly sw = inject(SwPush);
  private readonly http = inject(HttpClient);
  private readonly navegador = inject(NAVEGADOR);

  private readonly inscricao = toSignal(this.sw.isEnabled ? this.sw.subscription : of(null), {
    initialValue: null,
  });
  /** Muda quando a pessoa nega a permissão durante o ligar(). */
  private readonly permissao = signal(this.navegador.permissao());

  readonly situacao = computed<SituacaoAvisos>(() => {
    if (this.navegador.ehIphone() && !this.navegador.instalado()) {
      return 'instalar-no-iphone';
    }
    if (!this.sw.isEnabled || this.permissao() === 'indisponivel') {
      return 'sem-suporte';
    }
    if (this.permissao() === 'denied') {
      return 'bloqueado';
    }
    return this.inscricao() ? 'ligado' : 'desligado';
  });

  /** Pede a permissão, inscreve o aparelho e avisa a API. Lança Error com a mensagem para a pessoa. */
  async ligar(): Promise<void> {
    let chave: string;
    try {
      chave = (await firstValueFrom(this.http.get<{ chave: string }>('/api/push/chave-publica'))).chave;
    } catch (e) {
      throw new Error(e instanceof HttpErrorResponse && e.status === 404 ? SEM_SERVIDOR : 'Não foi possível ligar os avisos. Tente de novo.');
    }
    let inscricao: PushSubscription;
    try {
      inscricao = await this.sw.requestSubscription({ serverPublicKey: chave });
    } catch {
      this.permissao.set(this.navegador.permissao());
      throw new Error(this.permissao() === 'denied' ? BLOQUEADO : 'Não foi possível ligar os avisos neste celular.');
    }
    this.permissao.set(this.navegador.permissao());
    await firstValueFrom(this.http.post<void>('/api/push/inscricoes', inscricao.toJSON()));
  }

  async desligar(): Promise<void> {
    const atual = this.inscricao();
    if (!atual) {
      return;
    }
    await firstValueFrom(this.http.delete<void>('/api/push/inscricoes', { body: { endpoint: atual.endpoint } }));
    await this.sw.unsubscribe();
  }
}
