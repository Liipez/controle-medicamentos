import { inject, Injectable } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';

/** Avisos rápidos que aparecem embaixo da tela e somem sozinhos. */
@Injectable({ providedIn: 'root' })
export class AvisosService {
  private readonly snack = inject(MatSnackBar);

  sucesso(mensagem: string): void {
    this.snack.open(mensagem, 'OK', { duration: 4000, verticalPosition: 'bottom' });
  }

  erro(mensagem: string): void {
    this.snack.open(mensagem, 'OK', { duration: 4000, verticalPosition: 'bottom', panelClass: 'aviso-erro' });
  }
}
