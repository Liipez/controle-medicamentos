import { inject, Injectable, signal } from '@angular/core';
import { MatDialog } from '@angular/material/dialog';
import { Dose } from '../core/api';
import { AvisosService } from '../core/avisos.service';
import { lerProblema } from '../core/problema';
import { DoseService } from './dose.service';
import { PularDialogComponent } from './pular-dialog.component';

/**
 * Tomei e Pulei, iguais em toda tela que mostra doses (Hoje e a aba Hoje do paciente).
 * Cada tela tem a sua cópia (providers: [RegistroDoseService]) e recebe a dose nova em `aoMudar`.
 */
@Injectable()
export class RegistroDoseService {
  private readonly doses = inject(DoseService);
  private readonly avisos = inject(AvisosService);
  private readonly dialogo = inject(MatDialog);

  /** Ids das doses com uma chamada em andamento (evita mandar duas vezes). */
  private readonly ocupadas = signal<ReadonlySet<string>>(new Set());

  ocupada(id: string): boolean {
    return this.ocupadas().has(id);
  }

  tomar(dose: Dose, aoMudar: (nova: Dose) => void): void {
    if (!this.comecar(dose.id)) {
      return;
    }
    this.doses.tomar(dose.id).subscribe({
      next: (r) => {
        aoMudar(r.dose);
        if (r.aviso) {
          this.avisos.erro(r.aviso);
        } else {
          this.avisos.sucesso('Dose registrada');
        }
        this.terminar(dose.id);
      },
      error: (e) => {
        this.avisos.erro(lerProblema(e).mensagem);
        this.terminar(dose.id);
      },
    });
  }

  pular(dose: Dose, aoMudar: (nova: Dose) => void): void {
    if (this.ocupada(dose.id)) {
      return;
    }
    this.dialogo
      .open<PularDialogComponent, unknown, string>(PularDialogComponent, { width: '400px', maxWidth: '92vw' })
      .afterClosed()
      .subscribe((motivo) => {
        if (!motivo || !this.comecar(dose.id)) {
          return;
        }
        this.doses.pular(dose.id, motivo).subscribe({
          next: (r) => {
            aoMudar(r.dose);
            this.avisos.sucesso('Dose marcada como pulada');
            this.terminar(dose.id);
          },
          error: (e) => {
            this.avisos.erro(lerProblema(e).mensagem);
            this.terminar(dose.id);
          },
        });
      });
  }

  /** Marca a dose como ocupada. Devolve false se já estava (segundo toque). */
  private comecar(id: string): boolean {
    if (this.ocupadas().has(id)) {
      return false;
    }
    this.ocupadas.update((s) => new Set(s).add(id));
    return true;
  }

  private terminar(id: string): void {
    this.ocupadas.update((s) => {
      const novo = new Set(s);
      novo.delete(id);
      return novo;
    });
  }
}
