import { Component } from '@angular/core';
import { MatCardModule } from '@angular/material/card';

/** Missão F1: lista e cadastro de pacientes (veja docs/missao-f1-pacientes.md). */
@Component({
  selector: 'app-pacientes',
  imports: [MatCardModule],
  template: `
    <h2>Pacientes</h2>
    <mat-card appearance="outlined"><mat-card-content>Em construção — missão F1</mat-card-content></mat-card>
  `,
})
export class PacientesComponent {}
