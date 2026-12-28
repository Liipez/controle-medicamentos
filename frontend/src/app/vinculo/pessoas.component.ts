import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { FormGroup, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { Convite, PapelVinculo, Permissoes } from '../core/api';
import { AuthService } from '../core/auth/auth.service';
import { AvisosService } from '../core/avisos.service';
import { aplicarErrosNoFormulario, lerProblema } from '../core/problema';
import { ConfirmarDialogComponent, Confirmacao } from '../compartilhado/confirmar-dialog.component';
import { PAPEIS } from './papeis';
import { VinculoService } from './vinculo.service';

/** Missão F5: aba "Pessoas" da página do paciente. Quem cuida, convites e permissões. */
@Component({
  selector: 'app-pessoas',
  imports: [
    ReactiveFormsModule,
    MatButtonModule,
    MatCardModule,
    MatCheckboxModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatSelectModule,
    MatSlideToggleModule,
  ],
  templateUrl: './pessoas.component.html',
  styleUrl: './pessoas.component.scss',
})
export class PessoasComponent implements OnInit {
  private readonly vinculos = inject(VinculoService);
  private readonly auth = inject(AuthService);
  private readonly avisos = inject(AvisosService);
  private readonly dialogo = inject(MatDialog);
  private readonly router = inject(Router);

  readonly pacienteId = input.required<string>();
  /** O paciente já é uma conta (é para mim, ou o próprio paciente já aceitou). */
  readonly temAcessoProprio = input(false);

  readonly pessoas = signal<Convite[] | null>(null);
  readonly meuId = signal<string | null>(null);
  /** O meu vínculo com este paciente. */
  readonly eu = computed(() => this.pessoas()?.find((p) => p.usuarioId === this.meuId()) ?? null);
  readonly souResponsavel = computed(() => this.eu()?.papel === 'RESPONSAVEL');
  /** Só um "próprio paciente" por paciente: some se já tem acesso ou se já foi convidado. */
  readonly podeDarAcessoProprio = computed(
    () =>
      this.souResponsavel() &&
      !this.temAcessoProprio() &&
      !(this.pessoas() ?? []).some((p) => p.papel === 'PROPRIO_PACIENTE'),
  );
  readonly mostrandoAcessoProprio = signal(false);

  readonly PAPEIS = PAPEIS;
  readonly mostrandoFormulario = signal(false);
  readonly enviando = signal(false);

  readonly form = inject(NonNullableFormBuilder).group({
    email: ['', [Validators.required, Validators.email]],
    papel: ['FAMILIAR' as PapelVinculo],
    podeEditar: [false],
    podeRegistrarDose: [true],
    recebeAlertas: [true],
  });

  readonly formProprio = inject(NonNullableFormBuilder).group({
    email: ['', [Validators.required, Validators.email]],
  });

  ngOnInit(): void {
    this.auth.eu().subscribe({ next: (u) => this.meuId.set(u.id), error: () => this.meuId.set(null) });
    this.carregar();
  }

  carregar(): void {
    this.vinculos.doPaciente(this.pacienteId()).subscribe({
      next: (lista) => this.pessoas.set(lista),
      error: (erro) => this.avisos.erro(lerProblema(erro).mensagem),
    });
  }

  /** Mensagem pronta para quem ainda não tem conta: o endereço do app e o e-mail que deve usar. */
  linkWhatsApp(p: Convite): string {
    const mensagem =
      p.papel === 'PROPRIO_PACIENTE'
        ? `Oi! Cadastrei os seus remédios no Controle de Medicamentos. ` +
          `Crie sua conta com o e-mail ${p.email} para ver a hora de cada um e marcar quando tomar: ` +
          window.location.origin
        : `Oi! Estou usando o Controle de Medicamentos para cuidar da ${p.paciente}. ` +
          `Crie sua conta com o e-mail ${p.email} para me ajudar: ${window.location.origin}`;
    return 'https://wa.me/?text=' + encodeURIComponent(mensagem);
  }

  convidar(): void {
    if (this.form.invalid || this.enviando()) {
      return;
    }
    const dados = this.form.getRawValue();
    this.enviarConvite(this.form, { ...dados, email: dados.email.trim() }, () => this.mostrandoFormulario.set(false));
  }

  /**
   * O próprio paciente: marca Tomei/Pulei no celular dele, mas não muda remédios
   * (para não apagar nada sem querer) e não recebe os alertas da família.
   */
  darAcessoProprio(): void {
    if (this.formProprio.invalid || this.enviando()) {
      return;
    }
    const email = this.formProprio.getRawValue().email.trim();
    this.enviarConvite(
      this.formProprio,
      { email, papel: 'PROPRIO_PACIENTE', podeEditar: false, podeRegistrarDose: true, recebeAlertas: false },
      () => this.mostrandoAcessoProprio.set(false),
    );
  }

  private enviarConvite(form: FormGroup, dados: Parameters<VinculoService['convidar']>[1], depois: () => void): void {
    this.enviando.set(true);
    this.vinculos.convidar(this.pacienteId(), dados).subscribe({
      next: (convite) => {
        form.reset();
        depois();
        this.enviando.set(false);
        this.avisos.sucesso(
          convite.semConta
            ? 'Convite guardado. Mande o link para a pessoa criar a conta com este e-mail.'
            : 'Convite enviado. A pessoa vê o convite quando entrar no app.',
        );
        this.carregar();
      },
      error: (erro) => {
        const problema = lerProblema(erro);
        aplicarErrosNoFormulario(form, problema.campos);
        form.markAllAsTouched();
        this.avisos.erro(problema.mensagem);
        this.enviando.set(false);
      },
    });
  }

  /** Liga/desliga uma permissão e salva na hora. */
  mudarPermissao(pessoa: Convite, campo: keyof Permissoes, valor: boolean): void {
    const permissoes: Permissoes = {
      podeEditar: pessoa.podeEditar,
      podeRegistrarDose: pessoa.podeRegistrarDose,
      recebeAlertas: pessoa.recebeAlertas,
      [campo]: valor,
    };
    this.vinculos.alterarPermissoes(pessoa.id, permissoes).subscribe({
      next: (atualizada) => {
        this.pessoas.update((lista) => (lista ?? []).map((p) => (p.id === atualizada.id ? atualizada : p)));
        this.avisos.sucesso('Permissão salva');
      },
      error: (erro) => {
        this.avisos.erro(lerProblema(erro).mensagem);
        this.carregar(); // desfaz o toggle na tela
      },
    });
  }

  remover(pessoa: Convite): void {
    const sairEu = pessoa.usuarioId === this.meuId();
    const dados: Confirmacao = sairEu
      ? {
          titulo: 'Sair do cuidado deste paciente?',
          texto: 'Você deixa de ver os remédios e as doses dele. Para voltar, alguém precisa te convidar de novo.',
          botao: 'Sair',
        }
      : {
          titulo: pessoa.status === 'PENDENTE' ? 'Cancelar o convite?' : `Tirar ${pessoa.nome}?`,
          texto: 'A pessoa deixa de ver este paciente.',
          botao: pessoa.status === 'PENDENTE' ? 'Cancelar convite' : 'Tirar',
        };
    this.dialogo
      .open<ConfirmarDialogComponent, Confirmacao, boolean>(ConfirmarDialogComponent, {
        data: dados,
        width: '400px',
        maxWidth: '92vw',
      })
      .afterClosed()
      .subscribe((sim) => {
        if (!sim) {
          return;
        }
        this.vinculos.remover(pessoa.id).subscribe({
          next: () => {
            if (sairEu) {
              this.avisos.sucesso('Você saiu do cuidado deste paciente');
              this.router.navigateByUrl('/pacientes');
            } else {
              this.avisos.sucesso('Pronto');
              this.carregar();
            }
          },
          error: (erro) => this.avisos.erro(lerProblema(erro).mensagem),
        });
      });
  }
}
