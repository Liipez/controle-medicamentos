import { Component } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialogModule } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';

/** Confirma a exclusão da conta. Fecha devolvendo a senha digitada. */
@Component({
  selector: 'app-excluir-conta-dialog',
  imports: [ReactiveFormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    <h2 mat-dialog-title>Excluir a conta?</h2>
    <mat-dialog-content>
      <p>
        Isto apaga a sua conta e os pacientes de que você é responsável, com todos os remédios e o
        histórico. Não dá para desfazer.
      </p>
      <mat-form-field appearance="outline" class="campo">
        <mat-label>Sua senha</mat-label>
        <input matInput type="password" [formControl]="senha" autocomplete="current-password" />
      </mat-form-field>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancelar</button>
      <button mat-flat-button class="perigo" [disabled]="senha.invalid" [mat-dialog-close]="senha.value">
        Excluir a conta
      </button>
    </mat-dialog-actions>
  `,
  styles: `
    .campo {
      width: 100%;
    }
    .perigo {
      --mat-button-filled-container-color: var(--vermelho-tarja);
    }
  `,
})
export class ExcluirContaDialogComponent {
  readonly senha = new FormControl('', { nonNullable: true, validators: [Validators.required] });
}
