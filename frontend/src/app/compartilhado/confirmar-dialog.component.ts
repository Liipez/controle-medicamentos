import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';

export interface Confirmacao {
  titulo: string;
  texto: string;
  /** Texto do botão que confirma, ex.: "Desativar". */
  botao: string;
}

/** "Tem certeza?" Fecha devolvendo true só se a pessoa confirmar. */
@Component({
  selector: 'app-confirmar-dialog',
  imports: [MatDialogModule, MatButtonModule],
  template: `
    <h2 mat-dialog-title>{{ dados.titulo }}</h2>
    <mat-dialog-content>{{ dados.texto }}</mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancelar</button>
      <button mat-flat-button [mat-dialog-close]="true">{{ dados.botao }}</button>
    </mat-dialog-actions>
  `,
})
export class ConfirmarDialogComponent {
  readonly dados = inject<Confirmacao>(MAT_DIALOG_DATA);
}
