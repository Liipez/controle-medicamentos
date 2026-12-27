import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatTabsModule } from '@angular/material/tabs';
import { dataBr, Paciente } from '../core/api';
import { AvisosService } from '../core/avisos.service';
import { lerProblema } from '../core/problema';
import { RemediosComponent } from '../medicamento/remedios.component';
import { PainelComponent } from '../painel/painel.component';
import { PessoasComponent } from '../vinculo/pessoas.component';
import { PacienteService } from './paciente.service';

const ABAS = ['remedios', 'painel', 'pessoas'];

/** A página de um paciente, com as abas Remédios (F2), Painel (F4) e Pessoas (F5). */
@Component({
  selector: 'app-paciente-detalhe',
  imports: [RouterLink, MatButtonModule, MatIconModule, MatTabsModule, RemediosComponent, PainelComponent, PessoasComponent],
  template: `
    <a mat-button routerLink="/pacientes" class="voltar">
      <mat-icon>arrow_back</mat-icon>
      Pacientes
    </a>

    <h2>{{ paciente()?.nome }}</h2>
    @if (paciente()?.dataNascimento; as nascimento) {
      <p class="sub">Nascimento: {{ dataBr(nascimento) }}</p>
    }
    @if (paciente()?.observacoes; as obs) {
      <p class="sub">{{ obs }}</p>
    }

    <mat-tab-group [selectedIndex]="indiceAba()" (selectedIndexChange)="trocarAba($event)" mat-stretch-tabs>
      <mat-tab label="Remédios">
        <ng-template matTabContent>
          <div class="aba"><app-remedios [pacienteId]="id()" /></div>
        </ng-template>
      </mat-tab>
      <mat-tab label="Painel">
        <ng-template matTabContent>
          <div class="aba"><app-painel [pacienteId]="id()" /></div>
        </ng-template>
      </mat-tab>
      <mat-tab label="Pessoas">
        <ng-template matTabContent>
          <div class="aba"><app-pessoas [pacienteId]="id()" /></div>
        </ng-template>
      </mat-tab>
    </mat-tab-group>
  `,
  styles: `
    .voltar { margin-left: -12px; }
    h2 { margin-bottom: 4px; }
    .sub { margin: 0 0 4px; color: var(--mat-sys-on-surface-variant); }
    mat-tab-group { margin-top: 12px; }
    .aba { padding-top: 16px; }
  `,
})
export class PacienteDetalheComponent implements OnInit {
  private readonly pacientes = inject(PacienteService);
  private readonly avisos = inject(AvisosService);
  private readonly router = inject(Router);

  /** Vem da rota /pacientes/:id */
  readonly id = input.required<string>();
  /** Vem de ?aba=painel (assim o "voltar" do navegador volta para a mesma aba). */
  readonly aba = input<string>();

  readonly paciente = signal<Paciente | null>(null);
  readonly indiceAba = computed(() => Math.max(ABAS.indexOf(this.aba() ?? ''), 0));
  readonly dataBr = dataBr;

  ngOnInit(): void {
    this.pacientes.buscar(this.id()).subscribe({
      next: (p) => this.paciente.set(p),
      error: (erro) => this.avisos.erro(lerProblema(erro).mensagem),
    });
  }

  trocarAba(indice: number): void {
    this.router.navigate([], { queryParams: { aba: indice === 0 ? null : ABAS[indice] }, replaceUrl: true });
  }
}
