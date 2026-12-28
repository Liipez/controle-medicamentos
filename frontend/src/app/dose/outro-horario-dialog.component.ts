import { Component, inject } from '@angular/core';
import { AbstractControl, FormControl, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { horaDe } from '../core/api';

export interface OutroHorario {
  /** O horário da dose, no fuso do paciente: "2026-12-21T08:00:00-03:00". */
  horario: string;
  medicamento: string;
}

/**
 * "Tomei em outro horário": pergunta a hora em que tomou.
 * Fecha devolvendo o instante com o dia e o fuso do paciente, ex.: "2026-12-21T07:40:00-03:00".
 */
@Component({
  selector: 'app-outro-horario-dialog',
  imports: [ReactiveFormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    <h2 mat-dialog-title>Que horas tomou?</h2>
    <mat-dialog-content>
      <p>{{ dados.medicamento }}, dose das {{ horaDaDose }}</p>
      <mat-form-field appearance="outline" class="campo">
        <mat-label>Tomou às</mat-label>
        <input matInput type="time" [formControl]="hora" cdkFocusInitial />
      </mat-form-field>
      @if (hora.hasError('futuro')) {
        <p class="erro" role="alert">Não dá para ser depois de agora</p>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancelar</button>
      <button mat-flat-button [disabled]="hora.invalid" (click)="confirmar()">Registrar</button>
    </mat-dialog-actions>
  `,
  styles: `.campo { width: 100%; }`,
})
export class OutroHorarioDialogComponent {
  private readonly ref = inject<MatDialogRef<OutroHorarioDialogComponent, string>>(MatDialogRef);
  readonly dados = inject<OutroHorario>(MAT_DIALOG_DATA);

  readonly horaDaDose = horaDe(this.dados.horario);
  /** O dia da dose ("2026-12-21") e o fuso do paciente ("-03:00"), tirados do horário dela. */
  private readonly dia = this.dados.horario.substring(0, 10);
  private readonly fuso = fusoDe(this.dados.horario);

  readonly hora = new FormControl(this.horaDaDose, {
    nonNullable: true,
    validators: [Validators.required, (c) => this.naoNoFuturo(c)],
  });

  confirmar(): void {
    if (this.hora.invalid) {
      return;
    }
    this.ref.close(this.instante(this.hora.value));
  }

  private instante(hora: string): string {
    return `${this.dia}T${hora}:00${this.fuso}`;
  }

  private naoNoFuturo(c: AbstractControl): ValidationErrors | null {
    const hora = c.value as string;
    if (!hora) {
      return null;
    }
    // Comparar instantes (com fuso) é seguro: não depende do relógio do celular estar no fuso do paciente.
    return Date.parse(this.instante(hora)) > Date.now() ? { futuro: true } : null;
  }
}

/** "...T08:00:00-03:00" → "-03:00"; "...T11:00:00Z" → "Z". */
function fusoDe(iso: string): string {
  if (iso.endsWith('Z')) {
    return 'Z';
  }
  return iso.slice(-6);
}
