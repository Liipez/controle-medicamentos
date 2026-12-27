import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Medicamento, UnidadeMedida } from '../core/api';
import { AvisosService } from '../core/avisos.service';
import { aplicarErrosNoFormulario, lerProblema } from '../core/problema';
import { CompreiDialogComponent } from './comprei-dialog.component';
import { MedicamentoService } from './medicamento.service';
import { diasTexto, quantidadeTexto, UNIDADES } from './unidades';

/** Aba "Remédios" da página do paciente: lista com estoque, cadastro e "Comprei mais". */
@Component({
  selector: 'app-remedios',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    MatButtonModule,
    MatCardModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatSelectModule,
  ],
  templateUrl: './remedios.component.html',
  styleUrl: './remedios.component.scss',
})
export class RemediosComponent implements OnInit {
  private readonly medicamentos = inject(MedicamentoService);
  private readonly avisos = inject(AvisosService);
  private readonly dialogo = inject(MatDialog);

  readonly pacienteId = input.required<string>();

  private readonly router = inject(Router);

  /** Todos, ativos e parados. null = ainda carregando. */
  private readonly todos = signal<Medicamento[] | null>(null);
  /** Os que a pessoa toma hoje. null = ainda carregando; [] = carregou e não tem nenhum. */
  readonly remedios = computed(() => this.todos()?.filter((r) => r.ativo) ?? null);
  /** Os que a pessoa parou de tomar (ficam guardados com o histórico). */
  readonly parados = computed(() => (this.todos() ?? []).filter((r) => !r.ativo));
  readonly mostrandoParados = signal(false);

  readonly quantidadeTexto = quantidadeTexto;
  readonly diasTexto = diasTexto;
  readonly UNIDADES = UNIDADES;
  readonly unidades = Object.keys(UNIDADES) as UnidadeMedida[];

  readonly mostrandoFormulario = signal(false);
  readonly enviando = signal(false);

  // As mesmas regras do MedicamentoRequest.java.
  readonly form = inject(NonNullableFormBuilder).group({
    nome: ['', [Validators.required, Validators.maxLength(150)]],
    unidade: ['COMPRIMIDO' as UnidadeMedida, Validators.required],
    concentracao: ['', Validators.maxLength(50)],
    estoqueInicial: [null as number | null, Validators.min(0)],
    instrucoes: ['', Validators.maxLength(500)],
  });

  ngOnInit(): void {
    this.carregar();
  }

  carregar(): void {
    this.medicamentos.listar(this.pacienteId(), true).subscribe({
      next: (lista) => this.todos.set(lista),
      error: (erro) => this.avisos.erro(lerProblema(erro).mensagem),
    });
  }

  cadastrar(): void {
    if (this.form.invalid || this.enviando()) {
      return;
    }
    this.enviando.set(true);
    const dados = this.form.getRawValue();
    this.medicamentos
      .criar(this.pacienteId(), {
        nome: dados.nome.trim(),
        unidade: dados.unidade,
        concentracao: dados.concentracao.trim() || null,
        estoqueInicial: dados.estoqueInicial,
        instrucoes: dados.instrucoes.trim() || null,
      })
      .subscribe({
        next: () => {
          this.form.reset();
          this.mostrandoFormulario.set(false);
          this.enviando.set(false);
          this.avisos.sucesso('Remédio cadastrado. Toque nele para cadastrar a receita.');
          this.carregar();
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

  /** Voltou a tomar: reativa e leva para a página do remédio, onde se cadastra a receita. */
  voltarATomar(remedio: Medicamento): void {
    this.medicamentos.reativar(remedio.id).subscribe({
      next: (m) => {
        this.avisos.sucesso('Cadastre a receita de novo.');
        this.router.navigate(['/medicamentos', m.id]);
      },
      error: (erro) => this.avisos.erro(lerProblema(erro).mensagem),
    });
  }

  /** Abre a janela "Comprei mais" e, se a pessoa confirmar, soma no estoque. */
  comprei(remedio: Medicamento): void {
    this.dialogo
      .open<CompreiDialogComponent, unknown, number>(CompreiDialogComponent, {
        data: { nome: remedio.nome, unidade: remedio.unidade },
        width: '400px',
        maxWidth: '92vw',
      })
      .afterClosed()
      .subscribe((quantidade) => {
        if (!quantidade) {
          return; // cancelou
        }
        this.medicamentos.comprei(remedio.id, quantidade).subscribe({
          next: () => {
            this.avisos.sucesso('Estoque atualizado');
            this.carregar();
          },
          error: (erro) => this.avisos.erro(lerProblema(erro).mensagem),
        });
      });
  }
}
