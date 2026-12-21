import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { AuthService } from '../core/auth/auth.service';
import { aplicarErrosNoFormulario, lerProblema } from '../core/problema';

@Component({
  selector: 'app-cadastro',
  imports: [ReactiveFormsModule, RouterLink, MatButtonModule, MatCheckboxModule, MatFormFieldModule, MatInputModule],
  templateUrl: './cadastro.component.html',
})
export class CadastroComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  // As mesmas regras do CadastroRequest.java, para avisar antes de mandar.
  readonly form = inject(NonNullableFormBuilder).group({
    nome: ['', [Validators.required, Validators.maxLength(120)]],
    email: ['', [Validators.required, Validators.email]],
    senha: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
    aceitouTermosDeUso: [false, Validators.requiredTrue],
    aceitouTratamentoDadosSaude: [false, Validators.requiredTrue],
  });
  readonly erro = signal<string | null>(null);
  readonly enviando = signal(false);

  criar(): void {
    if (this.form.invalid || this.enviando()) {
      return;
    }
    this.erro.set(null);
    this.enviando.set(true);
    this.auth.cadastrar(this.form.getRawValue()).subscribe({
      next: () => this.router.navigateByUrl('/hoje'),
      error: (e) => {
        const p = lerProblema(e);
        this.erro.set(p.mensagem);
        aplicarErrosNoFormulario(this.form, p.campos);
        this.form.markAllAsTouched();
        this.enviando.set(false);
      },
    });
  }
}
