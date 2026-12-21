import { Component } from '@angular/core';
import { MatCardModule } from '@angular/material/card';

/** Missão F5: convites recebidos (aceitar / recusar). */
@Component({
  selector: 'app-convites',
  imports: [MatCardModule],
  template: `
    <h2>Convites</h2>
    <mat-card appearance="outlined"><mat-card-content>Em construção — missão F5</mat-card-content></mat-card>
  `,
})
export class ConvitesComponent {}
