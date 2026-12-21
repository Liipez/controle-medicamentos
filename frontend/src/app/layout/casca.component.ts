import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { catchError, of } from 'rxjs';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatToolbarModule } from '@angular/material/toolbar';
import { AuthService } from '../core/auth/auth.service';

/** A "moldura" das telas de quem já entrou: barra no topo, conteúdo e menu fixo embaixo. */
@Component({
  selector: 'app-casca',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, MatToolbarModule, MatButtonModule, MatIconModule, MatMenuModule],
  templateUrl: './casca.component.html',
  styleUrl: './casca.component.scss',
})
export class CascaComponent {
  private readonly auth = inject(AuthService);

  readonly usuario = toSignal(this.auth.eu().pipe(catchError(() => of(null))), { initialValue: null });

  sair(): void {
    this.auth.sair();
  }
}
