import { Component, computed, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormGroupDirective, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { AuthService } from '../core/auth/auth.service';
import { TokenStore } from '../core/auth/token.store';
import { AvisosService } from '../core/avisos.service';
import { aplicarErrosNoFormulario, lerProblema } from '../core/problema';
import { AvisosCelularComponent } from './avisos-celular.component';
import { ContaService } from './conta.service';
import { ExcluirContaDialogComponent } from './excluir-conta-dialog.component';

/** Minha conta: meus dados, trocar a senha, baixar ou excluir o que o app guarda. */
@Component({
  selector: 'app-minha-conta',
  imports: [
    AvisosCelularComponent,ReactiveFormsModule, MatButtonModule, MatCardModule, MatFormFieldModule, MatIconModule, MatInputModule],
  templateUrl: './minha-conta.component.html',
  styleUrl: './minha-conta.component.scss',
})
export class MinhaContaComponent {
  private readonly conta = inject(ContaService);
  private readonly avisos = inject(AvisosService);
  private readonly dialogo = inject(MatDialog);
  private readonly tokens = inject(TokenStore);
  private readonly router = inject(Router);
  private readonly fb = inject(NonNullableFormBuilder);

  /** O e-mail atual da conta: mudar o e-mail pede a senha. */
  private readonly emailAtual = signal('');

  readonly dados = this.fb.group({
    nome: ['', [Validators.required, Validators.maxLength(120)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(254)]],
    senhaAtual: [''],
  });
  readonly senha = this.fb.group({
    senhaAtual: ['', Validators.required],
    novaSenha: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
  });

  private readonly emailDigitado = toSignal(this.dados.controls.email.valueChanges, { initialValue: '' });
  readonly mudouEmail = computed(() => this.normalizar(this.emailDigitado()) !== this.emailAtual());
  readonly salvandoDados = signal(false);
  readonly trocandoSenha = signal(false);
  readonly baixando = signal(false);

  constructor() {
    inject(AuthService)
      .eu()
      .pipe(takeUntilDestroyed())
      .subscribe((u) => {
        this.emailAtual.set(u.email);
        this.dados.setValue({ nome: u.nome, email: u.email, senhaAtual: '' });
      });
    // A senha atual só é obrigatória quando o e-mail muda.
    this.dados.controls.email.valueChanges.pipe(takeUntilDestroyed(inject(DestroyRef))).subscribe(() => {
      const pede = this.normalizar(this.dados.controls.email.value) !== this.emailAtual();
      this.dados.controls.senhaAtual.setValidators(pede ? Validators.required : null);
      this.dados.controls.senhaAtual.updateValueAndValidity({ emitEvent: false });
    });
  }

  salvarDados(): void {
    if (this.dados.invalid || this.salvandoDados()) {
      return;
    }
    const { nome, email, senhaAtual } = this.dados.getRawValue();
    this.salvandoDados.set(true);
    this.conta.alterarDados({ nome: nome.trim(), email: email.trim(), senhaAtual: this.mudouEmail() ? senhaAtual : null })
      .subscribe({
        next: (u) => {
          this.emailAtual.set(u.email);
          this.dados.setValue({ nome: u.nome, email: u.email, senhaAtual: '' });
          this.salvandoDados.set(false);
          this.avisos.sucesso('Dados salvos');
        },
        error: (e) => {
          const p = lerProblema(e);
          aplicarErrosNoFormulario(this.dados, p.campos);
          this.salvandoDados.set(false);
          this.avisos.erro(p.mensagem);
        },
      });
  }

  /** `formulario`: para limpar também o "já enviado" (senão os campos vazios ficam vermelhos). */
  trocarSenha(formulario?: FormGroupDirective): void {
    if (this.senha.invalid || this.trocandoSenha()) {
      return;
    }
    const { senhaAtual, novaSenha } = this.senha.getRawValue();
    this.trocandoSenha.set(true);
    this.conta.trocarSenha(senhaAtual, novaSenha).subscribe({
      next: () => {
        if (formulario) {
          formulario.resetForm();
        } else {
          this.senha.reset();
        }
        this.trocandoSenha.set(false);
        this.avisos.sucesso('Senha trocada. Os outros aparelhos vão pedir para entrar de novo.');
      },
      error: (e) => {
        this.trocandoSenha.set(false);
        this.avisos.erro(lerProblema(e).mensagem);
      },
    });
  }

  baixarDados(): void {
    this.baixando.set(true);
    this.conta.baixarDados().subscribe({
      next: (arquivo) => {
        const url = URL.createObjectURL(arquivo);
        const link = document.createElement('a');
        link.href = url;
        link.download = 'meus-dados.json';
        link.click();
        URL.revokeObjectURL(url);
        this.baixando.set(false);
      },
      error: (e) => {
        this.baixando.set(false);
        this.avisos.erro(lerProblema(e).mensagem);
      },
    });
  }

  excluirConta(): void {
    this.dialogo
      .open(ExcluirContaDialogComponent, { width: '420px' })
      .afterClosed()
      .subscribe((senha?: string) => {
        if (!senha) {
          return;
        }
        this.conta.excluir(senha).subscribe({
          next: () => {
            this.tokens.apagar();
            this.router.navigateByUrl('/entrar');
          },
          error: (e) => this.avisos.erro(lerProblema(e).mensagem),
        });
      });
  }

  private normalizar(email: string): string {
    return email.trim().toLowerCase();
  }
}
