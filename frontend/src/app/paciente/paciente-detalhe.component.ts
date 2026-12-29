import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatTabsModule } from '@angular/material/tabs';
import { MatDialog } from '@angular/material/dialog';
import { dataBr, Paciente, PacienteRequest } from '../core/api';
import { AvisosService } from '../core/avisos.service';
import { lerProblema } from '../core/problema';
import { RemediosComponent } from '../medicamento/remedios.component';
import { HistoricoComponent } from '../historico/historico.component';
import { PainelComponent } from '../painel/painel.component';
import { PessoasComponent } from '../vinculo/pessoas.component';
import { AgendaPacienteComponent } from './agenda-paciente.component';
import { EditarPacienteDialogComponent } from './editar-paciente-dialog.component';
import { ExcluirPacienteDialogComponent } from './excluir-paciente-dialog.component';
import { PacienteService } from './paciente.service';

const ABAS = ['hoje', 'remedios', 'painel', 'pessoas', 'historico'];

/** A página de um paciente, com as abas Hoje, Remédios, Painel, Pessoas e Histórico. */
@Component({
  selector: 'app-paciente-detalhe',
  imports: [
    RouterLink,
    MatButtonModule,
    MatIconModule,
    MatTabsModule,
    AgendaPacienteComponent,
    RemediosComponent,
    PainelComponent,
    PessoasComponent,
    HistoricoComponent,
  ],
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

    @if (paciente(); as p) {
      @if (p.podeEditar || p.meuPapel === 'RESPONSAVEL') {
        <div class="acoes">
          @if (p.podeEditar) {
            <button mat-stroked-button (click)="editar()"><mat-icon>edit</mat-icon>Editar</button>
          }
          @if (p.meuPapel === 'RESPONSAVEL') {
            <button mat-button class="perigo" (click)="excluir()"><mat-icon>delete</mat-icon>Excluir paciente</button>
          }
        </div>
      }
    }

    <mat-tab-group class="abas-paciente" [selectedIndex]="indiceAba()" (selectedIndexChange)="trocarAba($event)" mat-stretch-tabs>
      <mat-tab label="Hoje">
        <ng-template matTabContent>
          <div class="aba"><app-agenda-paciente [pacienteId]="id()" /></div>
        </ng-template>
      </mat-tab>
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
          <div class="aba"><app-pessoas [pacienteId]="id()" [temAcessoProprio]="paciente()?.temAcessoProprio ?? false" /></div>
        </ng-template>
      </mat-tab>
      <mat-tab label="Histórico">
        <ng-template matTabContent>
          <div class="aba"><app-historico [pacienteId]="id()" /></div>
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
    .acoes { display: flex; flex-wrap: wrap; gap: 8px; margin: 8px 0 0; }
    .perigo { color: var(--vermelho-tarja); }
  `,
})
export class PacienteDetalheComponent implements OnInit {
  private readonly pacientes = inject(PacienteService);
  private readonly avisos = inject(AvisosService);
  private readonly router = inject(Router);
  private readonly dialogo = inject(MatDialog);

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

  editar(): void {
    const atual = this.paciente();
    if (!atual) {
      return;
    }
    this.dialogo
      .open<EditarPacienteDialogComponent, Paciente, PacienteRequest>(EditarPacienteDialogComponent, {
        data: atual,
        width: '440px',
        maxWidth: '92vw',
      })
      .afterClosed()
      .subscribe((dados) => {
        if (!dados) {
          return;
        }
        this.pacientes.editar(atual.id, dados).subscribe({
          next: (p) => {
            this.paciente.set(p);
            this.avisos.sucesso('Paciente atualizado');
          },
          error: (e) => this.avisos.erro(lerProblema(e).mensagem),
        });
      });
  }

  excluir(): void {
    const atual = this.paciente();
    if (!atual) {
      return;
    }
    this.dialogo
      .open(ExcluirPacienteDialogComponent, { data: { nome: atual.nome }, width: '440px', maxWidth: '92vw' })
      .afterClosed()
      .subscribe((confirmou?: boolean) => {
        if (!confirmou) {
          return;
        }
        this.pacientes.excluir(atual.id).subscribe({
          next: () => {
            this.avisos.sucesso('Paciente excluído');
            this.router.navigateByUrl('/pacientes');
          },
          error: (e) => this.avisos.erro(lerProblema(e).mensagem),
        });
      });
  }

  trocarAba(indice: number): void {
    this.router.navigate([], { queryParams: { aba: indice === 0 ? null : ABAS[indice] }, replaceUrl: true });
  }
}
