import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { Paciente } from '../core/api';
import { AuthService } from '../core/auth/auth.service';
import { AvisosService } from '../core/avisos.service';
import { aplicarErrosNoFormulario, lerProblema } from '../core/problema';
import { PacienteService } from './paciente.service';

/** Missão F1: lista e cadastro de pacientes. */
@Component({
  selector: 'app-pacientes',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    MatButtonModule,
    MatButtonToggleModule,
    MatCardModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
  ],
  templateUrl: './pacientes.component.html',
  styleUrl: './pacientes.component.scss',
})
export class PacientesComponent implements OnInit {
  private readonly pacientes = inject(PacienteService);
  private readonly avisos = inject(AvisosService);
  private readonly auth = inject(AuthService);

  /** ?para=mim (do botão "Cuidar dos meus remédios"): já marca "Meus". */
  readonly para = input<string>();

  /** null = ainda carregando; [] = carregou e não tem nenhum. */
  readonly lista = signal<Paciente[] | null>(null);

  /** Hoje, no formato do campo de data ("2026-12-22"), para não deixar escolher o futuro. */
  readonly hoje = new Date().toLocaleDateString('sv-SE');

  // As mesmas regras do PacienteRequest.java.
  readonly form = inject(NonNullableFormBuilder).group({
    nome: ['', [Validators.required, Validators.maxLength(120)]],
    dataNascimento: [''],
    observacoes: ['', Validators.maxLength(1000)],
    paraMim: [false],
  });
  readonly enviando = signal(false);

  /** A pergunta "De quem são os remédios?" some se eu já tenho o meu próprio cadastro. */
  readonly podeSerParaMim = computed(() => !(this.lista() ?? []).some((p) => p.souEu));

  ngOnInit(): void {
    if (this.para() === 'mim') {
      this.escolherParaMim(true);
    }
    this.pacientes.listar().subscribe({
      next: (resposta) => this.lista.set(resposta),
      error: (erro) => this.avisos.erro(lerProblema(erro).mensagem),
    });
  }

  cadastrar(): void {
    if (this.form.invalid || this.enviando()) {
      return;
    }
    this.enviando.set(true);
    const dados = this.form.getRawValue();
    this.pacientes
      .criar({
        nome: dados.nome.trim(),
        // Campo vazio vira null: a API entende null como "não informado".
        dataNascimento: dados.dataNascimento || null,
        observacoes: dados.observacoes.trim() || null,
        paraMim: dados.paraMim,
      })
      .subscribe({
        next: (novo) => {
          this.lista.update((atual) => [...(atual ?? []), novo]);
          this.form.reset();
          this.enviando.set(false);
          this.avisos.sucesso(novo.souEu ? 'Pronto! Toque no seu nome para cadastrar os remédios.' : 'Paciente cadastrado');
        },
        error: (erro) => {
          const problema = lerProblema(erro);
          aplicarErrosNoFormulario(this.form, problema.campos);
          this.form.markAllAsTouched();
          this.avisos.erro(problema.mensagem);
          this.enviando.set(false);
        },
      });
  }

  /** "Meus": marca e, se o nome estiver vazio, preenche com o nome da conta. */
  escolherParaMim(paraMim: boolean): void {
    this.form.controls.paraMim.setValue(paraMim);
    if (paraMim && !this.form.controls.nome.value.trim()) {
      this.auth.eu().subscribe({
        next: (eu) => {
          if (!this.form.controls.nome.value.trim()) {
            this.form.controls.nome.setValue(eu.nome);
          }
        },
        error: () => undefined, // sem o nome, a pessoa digita
      });
    }
  }

  /** "1945-03-10" → "10/03/1945" */
  dataBr(data: string): string {
    return data.split('-').reverse().join('/');
  }
}
