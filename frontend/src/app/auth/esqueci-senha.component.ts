import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { ContaService } from '../conta/conta.service';
import { lerProblema } from '../core/problema';

/** Pede o link para criar uma senha nova. A resposta é a mesma com ou sem conta. */
@Component({
  selector: 'app-esqueci-senha',
  imports: [ReactiveFormsModule, RouterLink, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    <main class="pagina-estreita">
      <h1>Esqueci minha senha</h1>
      @if (pedido()) {
        <p role="status">Se houver uma conta com este e-mail, mandamos um link para criar uma senha nova.</p>
        <p>O link vale por 1 hora. Veja também a caixa de spam.</p>
      } @else {
        <p>Digite o e-mail da sua conta. Vamos mandar um link para você criar uma senha nova.</p>
        <form [formGroup]="form" (ngSubmit)="pedir()">
          <mat-form-field appearance="outline">
            <mat-label>E-mail</mat-label>
            <input matInput type="email" formControlName="email" autocomplete="email" />
          </mat-form-field>
          @if (erro()) {
            <p class="erro" role="alert">{{ erro() }}</p>
          }
          <button mat-flat-button type="submit" [disabled]="form.invalid || enviando()">Mandar o link</button>
        </form>
      }
      <p class="rodape"><a routerLink="/entrar">Voltar para Entrar</a></p>
    </main>
  `,
})
export class EsqueciSenhaComponent {
  private readonly conta = inject(ContaService);

  readonly form = inject(NonNullableFormBuilder).group({
    email: ['', [Validators.required, Validators.email]],
  });
  readonly pedido = signal(false);
  readonly enviando = signal(false);
  readonly erro = signal<string | null>(null);

  pedir(): void {
    if (this.form.invalid || this.enviando()) {
      return;
    }
    this.enviando.set(true);
    this.erro.set(null);
    this.conta.esqueci(this.form.getRawValue().email.trim()).subscribe({
      next: () => this.pedido.set(true),
      error: (e) => {
        this.enviando.set(false);
        this.erro.set(lerProblema(e).mensagem);
      },
    });
  }
}
