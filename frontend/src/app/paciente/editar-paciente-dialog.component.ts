import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Paciente, PacienteRequest } from '../core/api';

/** Corrigir nome, nascimento e observações. Fecha devolvendo os dados novos. */
@Component({
  selector: 'app-editar-paciente-dialog',
  imports: [ReactiveFormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    <h2 mat-dialog-title>Editar paciente</h2>
    <form [formGroup]="form" (ngSubmit)="salvar()">
      <mat-dialog-content class="campos">
        <mat-form-field appearance="outline">
          <mat-label>Nome</mat-label>
          <input matInput formControlName="nome" />
          @if (form.controls.nome.hasError('required')) {
            <mat-error>Informe o nome</mat-error>
          }
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Data de nascimento (opcional)</mat-label>
          <input matInput type="date" formControlName="dataNascimento" [max]="hoje" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Observações (opcional)</mat-label>
          <textarea matInput formControlName="observacoes" rows="3"></textarea>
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
  `,
})
export class EditarPacienteDialogComponent {
  private readonly ref = inject<MatDialogRef<EditarPacienteDialogComponent, PacienteRequest>>(MatDialogRef);
  private readonly paciente = inject<Paciente>(MAT_DIALOG_DATA);

  /** Data de nascimento não pode ser no futuro. "Hoje" do celular: só para limitar o calendário. */
  readonly hoje = new Date().toLocaleDateString('sv-SE');

  readonly form = inject(NonNullableFormBuilder).group({
    nome: [this.paciente.nome, [Validators.required, Validators.maxLength(120)]],
    dataNascimento: [this.paciente.dataNascimento ?? ''],
    observacoes: [this.paciente.observacoes ?? '', Validators.maxLength(1000)],
  });

  salvar(): void {
    if (this.form.invalid) {
      return;
    }
    const d = this.form.getRawValue();
    this.ref.close({
      nome: d.nome.trim(),
      dataNascimento: d.dataNascimento || null,
      observacoes: d.observacoes.trim() || null,
    });
  }
}
