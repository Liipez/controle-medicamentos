import { Component, inject, OnInit, signal } from '@angular/core';
import { Router } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { Convite } from '../core/api';
import { AvisosService } from '../core/avisos.service';
import { lerProblema } from '../core/problema';
import { PAPEIS } from './papeis';
import { VinculoService } from './vinculo.service';

/** Missão F5: os convites que eu recebi, com Aceitar e Recusar. */
@Component({
  selector: 'app-convites',
  imports: [MatButtonModule, MatCardModule],
  template: `
    <h2>Convites</h2>
    @if (convites(); as lista) {
      @for (c of lista; track c.id) {
        <mat-card appearance="outlined" class="convite">
          <mat-card-content>
            <strong>{{ c.paciente }}</strong>
            <div class="sub">
              {{ c.convidadoPor ?? 'Alguém' }} convidou você para ajudar a cuidar, como {{ PAPEIS[c.papel] }}.
            </div>
          </mat-card-content>
          <mat-card-actions align="end">
            <button mat-button [disabled]="ocupado() === c.id" (click)="recusar(c)">Recusar</button>
            <button mat-flat-button [disabled]="ocupado() === c.id" (click)="aceitar(c)">Aceitar</button>
          </mat-card-actions>
        </mat-card>
      } @empty {
        <p class="vazio">Nenhum convite esperando resposta.</p>
      }
    }
  `,
  styles: `
    .convite { margin-bottom: 12px; }
    .sub { margin-top: 4px; color: var(--mat-sys-on-surface-variant); }
    .vazio { text-align: center; color: var(--mat-sys-on-surface-variant); }
  `,
})
export class ConvitesComponent implements OnInit {
  private readonly vinculos = inject(VinculoService);
  private readonly avisos = inject(AvisosService);
  private readonly router = inject(Router);

  readonly convites = signal<Convite[] | null>(null);
  /** Id do convite com resposta em andamento (evita dois toques). */
  readonly ocupado = signal<string | null>(null);
  readonly PAPEIS = PAPEIS;

  ngOnInit(): void {
    this.vinculos.meusConvites().subscribe({
      next: (lista) => this.convites.set(lista),
      error: (erro) => this.avisos.erro(lerProblema(erro).mensagem),
    });
  }

  aceitar(c: Convite): void {
    this.ocupado.set(c.id);
    this.vinculos.aceitar(c.id).subscribe({
      next: () => {
        this.avisos.sucesso(`Agora você ajuda a cuidar de ${c.paciente}`);
        this.router.navigate(['/pacientes', c.pacienteId]);
      },
      error: (erro) => {
        this.avisos.erro(lerProblema(erro).mensagem);
        this.ocupado.set(null);
      },
    });
  }

  recusar(c: Convite): void {
    this.ocupado.set(c.id);
    this.vinculos.recusar(c.id).subscribe({
      next: () => {
        this.convites.update((lista) => (lista ?? []).filter((x) => x.id !== c.id));
        this.ocupado.set(null);
        this.avisos.sucesso('Convite recusado');
      },
      error: (erro) => {
        this.avisos.erro(lerProblema(erro).mensagem);
        this.ocupado.set(null);
      },
    });
  }
}
