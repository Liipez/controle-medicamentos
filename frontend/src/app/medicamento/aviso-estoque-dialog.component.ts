import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';

/** Com quantos dias de antecedência avisar que o remédio está acabando. Fecha com o número. */
@Component({
  selector: 'app-aviso-estoque-dialog',
  imports: [ReactiveFormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    <h2 mat-dialog-title>Quando avisar</h2>
    <mat-dialog-content>
      <p>Avisar quando o remédio der para quantos dias?</p>
      <mat-form-field appearance="outline" class="campo">
        <mat-label>Dias</mat-label>
        <input matInput type="number" inputmode="numeric" min="1" max="60" [formControl]="dias" cdkFocusInitial />
        <mat-hint>De 1 a 60. Dá tempo de comprar antes de acabar.</mat-hint>
        @if (dias.invalid) {
          <mat-error>De 1 a 60 dias</mat-error>
        }
      </mat-form-field>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancelar</button>
      <button mat-flat-button [disabled]="dias.invalid" (click)="confirmar()">Salvar</button>
    </mat-dialog-actions>
  `,
  styles: `.campo { width: 100%; }`,
})
export class AvisoEstoqueDialogComponent {
  private readonly ref = inject<MatDialogRef<AvisoEstoqueDialogComponent, number>>(MatDialogRef);
  private readonly dados = inject<{ dias: number }>(MAT_DIALOG_DATA);

  // A mesma regra do AvisoEstoqueRequest.java.
  readonly dias = inject(NonNullableFormBuilder).control<number | null>(this.dados.dias, [
    Validators.required,
    Validators.min(1),
    Validators.max(60),
    Validators.pattern(/^\d+$/),
  ]);

  confirmar(): void {
    if (this.dias.valid && this.dias.value !== null) {
      this.ref.close(this.dias.value);
    }
  }
}
