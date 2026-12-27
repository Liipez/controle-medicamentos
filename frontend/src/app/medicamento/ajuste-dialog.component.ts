import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { UnidadeMedida } from '../core/api';
import { naoEmBranco } from '../core/validadores';
import { quantidadeTexto, UNIDADES } from './unidades';

export interface Ajuste {
  /** Diferença: positivo soma, negativo subtrai. */
  quantidade: number;
  motivo: string;
}

/** "Corrigir quantidade": a pessoa diz quanto TEM de verdade; a janela calcula a diferença. */
@Component({
  selector: 'app-ajuste-dialog',
  imports: [ReactiveFormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    <h2 mat-dialog-title>Corrigir quantidade</h2>
    <mat-dialog-content>
      <p>O app acha que tem <strong>{{ atual }}</strong>.</p>
      <form [formGroup]="form" class="campos">
        <mat-form-field appearance="outline">
          <mat-label>Quantos {{ unidade }} tem de verdade?</mat-label>
          <input matInput type="number" inputmode="decimal" min="0" formControlName="real" cdkFocusInitial />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Motivo</mat-label>
          <input matInput formControlName="motivo" maxlength="255" placeholder="Ex.: contei a cartela" />
        </mat-form-field>
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancelar</button>
      <button mat-flat-button [disabled]="form.invalid || semMudanca()" (click)="confirmar()">Corrigir</button>
    </mat-dialog-actions>
  `,
  styles: `.campos { display: flex; flex-direction: column; } mat-form-field { width: 100%; }`,
})
export class AjusteDialogComponent {
  private readonly ref = inject(MatDialogRef<AjusteDialogComponent, Ajuste>);

  readonly dados = inject<{ quantidade: number; unidade: UnidadeMedida }>(MAT_DIALOG_DATA);
  readonly unidade = UNIDADES[this.dados.unidade].varias;
  readonly atual = quantidadeTexto(this.dados.quantidade, this.dados.unidade);

  readonly form = inject(NonNullableFormBuilder).group({
    real: [null as number | null, [Validators.required, Validators.min(0)]],
    motivo: ['', [Validators.required, Validators.maxLength(255), naoEmBranco]],
  });

  semMudanca(): boolean {
    return this.form.controls.real.value === this.dados.quantidade;
  }

  confirmar(): void {
    const { real, motivo } = this.form.getRawValue();
    // Arredonda para 2 casas: evita 0.30000000000000004
    const diferenca = Math.round(((real ?? 0) - this.dados.quantidade) * 100) / 100;
    this.ref.close({ quantidade: diferenca, motivo: motivo.trim() });
  }
}
