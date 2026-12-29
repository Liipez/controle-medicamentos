import { Component, inject, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { Dose, diaCurto, horaDe } from '../core/api';
import { AvisosService } from '../core/avisos.service';
import { lerProblema } from '../core/problema';
import { DoseService } from '../dose/dose.service';

export interface DiaDoses {
  pacienteId: string;
  data: string;
}

/** As doses de um dia do calendário, só para ver (marcar é na aba Hoje). */
@Component({
  selector: 'app-dia-doses-dialog',
  imports: [MatButtonModule, MatDialogModule],
  template: `
    <h2 mat-dialog-title>{{ titulo }}</h2>
    <mat-dialog-content>
      @if (doses(); as lista) {
        <ul>
          @for (d of lista; track d.id) {
            <li>
              <span class="hora">{{ horaDe(d.horario) }}</span>
              <span>
                <strong>{{ d.medicamento }}@if (d.concentracao) { {{ d.concentracao }}}</strong>
                <span class="situacao" [class]="d.status">{{ situacao(d) }}</span>
              </span>
            </li>
          } @empty {
            <p class="vazio">Nenhuma dose neste dia.</p>
          }
        </ul>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Fechar</button>
    </mat-dialog-actions>
  `,
  styles: `
    ul { list-style: none; margin: 0; padding: 0; }
    li { display: grid; grid-template-columns: 3.2rem 1fr; gap: 8px; padding: 8px 0; }
    li + li { border-top: 1px solid var(--mat-sys-outline-variant); }
    .hora { font-variant-numeric: tabular-nums; color: var(--mat-sys-on-surface-variant); }
    .situacao { display: block; font-size: 0.9rem; color: var(--mat-sys-on-surface-variant); }
    .situacao.TOMADA { color: var(--verde-tomado); }
    .situacao.PERDIDA { color: var(--vermelho-tarja); }
    .vazio { color: var(--mat-sys-on-surface-variant); }
  `,
})
export class DiaDosesDialogComponent implements OnInit {
  private readonly dados = inject<DiaDoses>(MAT_DIALOG_DATA);
  private readonly servico = inject(DoseService);
  private readonly avisos = inject(AvisosService);

  readonly doses = signal<Dose[] | null>(null);
  readonly titulo = diaCurto(this.dados.data);
  readonly horaDe = horaDe;

  ngOnInit(): void {
    this.servico.agendaDoPaciente(this.dados.pacienteId, this.dados.data).subscribe({
      next: (agenda) => this.doses.set(agenda.doses),
      error: (erro) => this.avisos.erro(lerProblema(erro).mensagem),
    });
  }

  situacao(d: Dose): string {
    switch (d.status) {
      case 'TOMADA':
        return `Tomada às ${horaDe(d.tomadaEm ?? d.horario)}${d.registradaPor ? ` por ${d.registradaPor}` : ''}`;
      case 'PULADA':
        return d.observacao ? `Pulada: ${d.observacao}` : 'Pulada';
      case 'PERDIDA':
        return 'Não registrada';
      default:
        return 'A tomar';
    }
  }
}
