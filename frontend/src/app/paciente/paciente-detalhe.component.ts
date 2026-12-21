import { Component, input } from '@angular/core';
import { MatCardModule } from '@angular/material/card';

/** Página de um paciente, com abas: Remédios (F2), Receita (F3), Painel (F4), Pessoas (F5). */
@Component({
  selector: 'app-paciente-detalhe',
  imports: [MatCardModule],
  template: `
    <h2>Paciente</h2>
    <mat-card appearance="outlined"><mat-card-content>Em construção — missões F2 a F5</mat-card-content></mat-card>
  `,
})
export class PacienteDetalheComponent {
  /** Vem da rota /pacientes/:id */
  readonly id = input.required<string>();
}
