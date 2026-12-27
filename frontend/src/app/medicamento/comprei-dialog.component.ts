import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { UnidadeMedida } from '../core/api';
import { UNIDADES } from './unidades';

/** Pergunta quanto chegou do remédio. Fecha devolvendo a quantidade (ou nada, se cancelar). */
@Component({
  selector: 'app-comprei-dialog',
  imports: [ReactiveFormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    <h2 mat-dialog-title>Comprei mais {{ dados.nome }}</h2>
    <mat-dialog-content>
      <mat-form-field appearance="outline" class="campo">
        <mat-label>Quantos {{ unidade }} chegaram?</mat-label>
        <input matInput type="number" inputmode="decimal" min="0" [formControl]="quantidade" cdkFocusInitial />
        @if (quantidade.hasError('min')) {
          <mat-error>Tem que ser mais que zero</mat-error>
        }
      </mat-form-field>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancelar</button>
      <button mat-flat-button [disabled]="quantidade.invalid" (click)="confirmar()">Somar no estoque</button>
    </mat-dialog-actions>
  `,
  styles: `.campo { width: 100%; margin-top: 8px; }`,
})
export class CompreiDialogComponent {
  private readonly ref = inject(MatDialogRef<CompreiDialogComponent, number>);

  /** O remédio, mandado por quem abriu a janela. */
  readonly dados = inject<{ nome: string; unidade: UnidadeMedida }>(MAT_DIALOG_DATA);
  readonly unidade = UNIDADES[this.dados.unidade].varias;

  // A mesma regra do EntradaEstoqueRequest.java: obrigatório e maior que zero.
  readonly quantidade = inject(NonNullableFormBuilder).control<number | null>(null, [
    Validators.required,
    Validators.min(0.01),
  ]);

  confirmar(): void {
    this.ref.close(this.quantidade.value);
  }
}
