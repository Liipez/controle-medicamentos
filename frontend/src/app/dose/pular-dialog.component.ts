import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { naoEmBranco } from '../core/validadores';

/** Pergunta o motivo de pular a dose. Fecha devolvendo o motivo (ou nada, se cancelar). */
@Component({
  selector: 'app-pular-dialog',
  imports: [ReactiveFormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    <h2 mat-dialog-title>Pular esta dose?</h2>
    <mat-dialog-content>
      <mat-form-field appearance="outline" class="campo">
        <mat-label>Motivo</mat-label>
        <input matInput [formControl]="motivo" maxlength="255" placeholder="Ex.: pressão baixa" cdkFocusInitial />
      </mat-form-field>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancelar</button>
      <button mat-flat-button [disabled]="motivo.invalid" (click)="confirmar()">Pular dose</button>
    </mat-dialog-actions>
  `,
  styles: `.campo { width: 100%; }`,
})
export class PularDialogComponent {
  private readonly ref = inject(MatDialogRef<PularDialogComponent, string>);

  readonly motivo = inject(NonNullableFormBuilder).control('', [Validators.required, Validators.maxLength(255), naoEmBranco]);

  confirmar(): void {
    this.ref.close(this.motivo.value.trim());
  }
}
