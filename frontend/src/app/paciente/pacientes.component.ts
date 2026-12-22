import { Component, inject, OnInit, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { Paciente } from '../core/api';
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

  /** null = ainda carregando; [] = carregou e não tem nenhum. */
  readonly lista = signal<Paciente[] | null>(null);

  /** Hoje, no formato do campo de data ("2026-12-22"), para não deixar escolher o futuro. */
  readonly hoje = new Date().toLocaleDateString('sv-SE');

  // As mesmas regras do PacienteRequest.java.
  readonly form = inject(NonNullableFormBuilder).group({
    nome: ['', [Validators.required, Validators.maxLength(120)]],
    dataNascimento: [''],
    observacoes: ['', Validators.maxLength(1000)],
  });
  readonly enviando = signal(false);

  ngOnInit(): void {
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
      })
      .subscribe({
        next: (novo) => {
          this.lista.update((atual) => [...(atual ?? []), novo]);
          this.form.reset();
          this.enviando.set(false);
          this.avisos.sucesso('Paciente cadastrado');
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

  /** "1945-03-10" → "10/03/1945" */
  dataBr(data: string): string {
    return data.split('-').reverse().join('/');
  }
}
