import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { AuthService } from '../core/auth/auth.service';
import { lerProblema } from '../core/problema';

@Component({
  selector: 'app-entrar',
  imports: [ReactiveFormsModule, RouterLink, MatButtonModule, MatFormFieldModule, MatInputModule],
  templateUrl: './entrar.component.html',
})
export class EntrarComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  readonly form = inject(NonNullableFormBuilder).group({
    email: ['', [Validators.required, Validators.email]],
    senha: ['', Validators.required],
  });
  readonly erro = signal<string | null>(null);
  readonly enviando = signal(false);

  entrar(): void {
    if (this.form.invalid || this.enviando()) {
      return;
    }
    this.erro.set(null);
    this.enviando.set(true);
    const { email, senha } = this.form.getRawValue();
    this.auth.entrar(email, senha).subscribe({
      next: () => this.router.navigateByUrl('/hoje'),
      error: (e) => {
        this.erro.set(lerProblema(e).mensagem);
        this.enviando.set(false);
      },
    });
  }
}
