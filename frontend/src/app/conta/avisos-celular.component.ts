import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { AvisosService } from '../core/avisos.service';
import { AvisosCelularService } from './avisos-celular.service';

/** O bloco "Avisos neste celular" de Minha conta: liga e desliga, ou explica por que não dá. */
@Component({
  selector: 'app-avisos-celular',
  imports: [MatButtonModule, MatIconModule],
  template: `
    @switch (celular.situacao()) {
      @case ('ligado') {
        <p class="estado ok"><mat-icon aria-hidden="true">notifications_active</mat-icon> Avisos ligados neste celular</p>
        <button mat-stroked-button [disabled]="trabalhando()" (click)="desligar()">Desligar</button>
      }
      @case ('desligado') {
        <p class="sub">O celular avisa na hora de cada remédio, mesmo com o app fechado.</p>
        <button mat-flat-button [disabled]="trabalhando()" (click)="ligar()">
          <mat-icon>notifications</mat-icon>
          Receber avisos neste celular
        </button>
      }
      @case ('instalar-no-iphone') {
        <p>No iPhone, primeiro instale o app: toque em Compartilhar e depois em Adicionar à Tela de Início.</p>
        <p class="sub">Depois, abra o app pelo ícone e volte aqui.</p>
      }
      @case ('bloqueado') {
        <p>Os avisos estão bloqueados nas configurações do navegador.</p>
        <p class="sub">Libere as notificações deste site nas configurações e volte aqui.</p>
      }
      @default {
        <p>Este navegador não recebe avisos. Os lembretes continuam chegando por e-mail.</p>
      }
    }
  `,
  styles: `
    .estado { display: flex; align-items: center; gap: 8px; font-weight: 700; }
    .ok { color: var(--verde-tomado); }
    .sub { color: var(--mat-sys-on-surface-variant); }
    button { min-height: 48px; }
  `,
})
export class AvisosCelularComponent {
  protected readonly celular = inject(AvisosCelularService);
  private readonly avisos = inject(AvisosService);
  readonly trabalhando = signal(false);

  async ligar(): Promise<void> {
    await this.executar(() => this.celular.ligar(), 'Avisos ligados neste celular');
  }

  async desligar(): Promise<void> {
    await this.executar(() => this.celular.desligar(), 'Avisos desligados neste celular');
  }

  private async executar(acao: () => Promise<void>, sucesso: string): Promise<void> {
    this.trabalhando.set(true);
    try {
      await acao();
      this.avisos.sucesso(sucesso);
    } catch (e) {
      this.avisos.erro(e instanceof Error ? e.message : 'Não deu certo. Tente de novo.');
    } finally {
      this.trabalhando.set(false);
    }
  }
}
