import { Component, inject, input, signal } from '@angular/core';
import { AbstractControl, NonNullableFormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { ContaService } from '../conta/conta.service';
import { AvisosService } from '../core/avisos.service';
import { lerProblema } from '../core/problema';

function iguais(grupo: AbstractControl): ValidationErrors | null {
  const { novaSenha, repetir } = grupo.value as { novaSenha: string; repetir: string };
  return repetir && novaSenha !== repetir ? { diferentes: true } : null;
}

/** A página do link do e-mail: cria a senha nova. */
@Component({
  selector: 'app-redefinir-senha',
  imports: [ReactiveFormsModule, RouterLink, MatButtonModule, MatFormFieldModule, MatInputModule],
  template: `
    <main class="pagina-estreita">
      <h1>Senha nova</h1>
      @if (!token() || erro()) {
        <p class="erro" role="alert">{{ erro() ?? 'Este link não vale mais. Peça outro.' }}</p>
        <p><a routerLink="/esqueci-senha">Pedir outro link</a></p>
      } @else {
        <form [formGroup]="form" (ngSubmit)="salvar()">
          <mat-form-field appearance="outline">
            <mat-label>Senha nova</mat-label>
            <input matInput type="password" formControlName="novaSenha" autocomplete="new-password" />
            <mat-hint>Pelo menos 8 caracteres</mat-hint>
          </mat-form-field>
          <mat-form-field appearance="outline">
            <mat-label>Repita a senha nova</mat-label>
            <input matInput type="password" formControlName="repetir" autocomplete="new-password" />
          </mat-form-field>
          @if (form.hasError('diferentes')) {
            <p class="erro">As duas senhas não são iguais</p>
          }
          <button mat-flat-button type="submit" [disabled]="form.invalid || enviando()">Salvar a senha nova</button>
        </form>
      }
      <p class="rodape"><a routerLink="/entrar">Voltar para Entrar</a></p>
    </main>
  `,
})
export class RedefinirSenhaComponent {
  private readonly conta = inject(ContaService);
  private readonly avisos = inject(AvisosService);
  private readonly router = inject(Router);

  /** Vem do link do e-mail: /redefinir-senha?token=... */
  readonly token = input<string>();

  readonly form = inject(NonNullableFormBuilder).group(
    {
      novaSenha: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
      repetir: ['', Validators.required],
    },
    { validators: iguais },
  );
  readonly enviando = signal(false);
  readonly erro = signal<string | null>(null);

  salvar(): void {
    const token = this.token();
    if (!token || this.form.invalid || this.enviando()) {
      return;
    }
    this.enviando.set(true);
    this.conta.redefinir(token, this.form.getRawValue().novaSenha).subscribe({
      next: () => {
        this.avisos.sucesso('Senha trocada. Entre com a senha nova.');
        this.router.navigateByUrl('/entrar');
      },
      error: (e) => {
        this.enviando.set(false);
        this.erro.set(lerProblema(e).mensagem);
      },
    });
  }
}
