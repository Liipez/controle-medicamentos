import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Medicamento, MedicamentoEdicao, UnidadeMedida } from '../core/api';
import { UNIDADES } from './unidades';

/** Corrigir nome, concentração, unidade e instruções. Fecha devolvendo os dados novos. */
@Component({
  selector: 'app-editar-remedio-dialog',
  imports: [ReactiveFormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule, MatSelectModule],
  template: `
    <h2 mat-dialog-title>Editar remédio</h2>
    <form [formGroup]="form" (ngSubmit)="salvar()">
      <mat-dialog-content class="campos">
        <mat-form-field appearance="outline">
          <mat-label>Nome do remédio</mat-label>
          <input matInput formControlName="nome" />
          @if (form.controls.nome.hasError('required')) {
            <mat-error>Informe o nome</mat-error>
          }
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Concentração (opcional)</mat-label>
          <input matInput formControlName="concentracao" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Como é contado</mat-label>
          <mat-select formControlName="unidade">
            @for (u of unidades; track u) {
              <mat-option [value]="u">{{ UNIDADES[u].uma }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
        @if (mudouUnidade()) {
          <p class="aviso" role="status">A quantidade em estoque não muda: confira depois de salvar.</p>
        }
        <mat-form-field appearance="outline">
          <mat-label>Instruções (opcional)</mat-label>
          <textarea matInput formControlName="instrucoes" rows="2"></textarea>
        </mat-form-field>
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" mat-dialog-close>Cancelar</button>
        <button mat-flat-button type="submit" [disabled]="form.invalid">Salvar</button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    .campos { display: flex; flex-direction: column; gap: 4px; padding-top: 8px; }
    .aviso { margin: -4px 0 12px; color: var(--mat-sys-on-secondary-container); background: var(--mat-sys-secondary-container); padding: 8px 12px; border-radius: 8px; }
  `,
})
export class EditarRemedioDialogComponent {
  private readonly ref = inject<MatDialogRef<EditarRemedioDialogComponent, MedicamentoEdicao>>(MatDialogRef);
  private readonly remedio = inject<Medicamento>(MAT_DIALOG_DATA);

  readonly UNIDADES = UNIDADES;
  readonly unidades = Object.keys(UNIDADES) as UnidadeMedida[];

  // As mesmas regras do MedicamentoEdicaoRequest.java.
  readonly form = inject(NonNullableFormBuilder).group({
    nome: [this.remedio.nome, [Validators.required, Validators.maxLength(150)]],
    unidade: [this.remedio.unidade, Validators.required],
    concentracao: [this.remedio.concentracao ?? '', Validators.maxLength(50)],
    instrucoes: [this.remedio.instrucoes ?? '', Validators.maxLength(500)],
  });

  private readonly unidade = toSignal(this.form.controls.unidade.valueChanges, { initialValue: this.remedio.unidade });
  readonly mudouUnidade = computed(() => this.unidade() !== this.remedio.unidade);

  salvar(): void {
    if (this.form.invalid) {
      return;
    }
    const d = this.form.getRawValue();
    this.ref.close({
      nome: d.nome.trim(),
      unidade: d.unidade,
      // Campos que esta tela não mostra vão como estão (a API troca todos de uma vez).
      principioAtivo: this.remedio.principioAtivo,
      concentracao: d.concentracao.trim() || null,
      formaFarmaceutica: this.remedio.formaFarmaceutica,
      instrucoes: d.instrucoes.trim() || null,
    });
  }
}
