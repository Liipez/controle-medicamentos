import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';

/** "Tem certeza?" forte: só libera depois de digitar o nome do paciente. Fecha com true. */
@Component({
  selector: 'app-excluir-paciente-dialog',
  imports: [ReactiveFormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    <h2 mat-dialog-title>Excluir {{ dados.nome }}?</h2>
    <mat-dialog-content>
      <p>
        Isto apaga o paciente com todos os remédios, receitas e o histórico de doses, para todas as
        pessoas que cuidam dele. Não dá para desfazer.
      </p>
      <mat-form-field appearance="outline" class="campo">
        <mat-label>Digite o nome do paciente para confirmar</mat-label>
        <input matInput [formControl]="nome" autocomplete="off" />
      </mat-form-field>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancelar</button>
      <button mat-flat-button class="perigo" [disabled]="!confere()" [mat-dialog-close]="true">Excluir</button>
    </mat-dialog-actions>
  `,
  styles: `
    .campo { width: 100%; }
    .perigo { --mat-button-filled-container-color: var(--vermelho-tarja); }
  `,
})
export class ExcluirPacienteDialogComponent {
  readonly dados = inject<{ nome: string }>(MAT_DIALOG_DATA);
  readonly nome = new FormControl('', { nonNullable: true });
  private readonly digitado = toSignal(this.nome.valueChanges, { initialValue: '' });

  readonly confere = computed(() => limpar(this.digitado()) === limpar(this.dados.nome));
}

function limpar(texto: string): string {
  return texto.trim().replace(/\s+/g, ' ').toLocaleLowerCase('pt-BR');
}
