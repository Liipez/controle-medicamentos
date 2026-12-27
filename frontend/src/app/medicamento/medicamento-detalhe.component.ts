import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { dataBr, Estoque, Medicamento, MedicamentoEdicao, Posologia, TipoMovimentacao, TipoPosologia } from '../core/api';
import { AvisosService } from '../core/avisos.service';
import { aplicarErrosNoFormulario, lerProblema } from '../core/problema';
import { ConfirmarDialogComponent, Confirmacao } from '../compartilhado/confirmar-dialog.component';
import { Ajuste, AjusteDialogComponent } from './ajuste-dialog.component';
import { AvisoEstoqueDialogComponent } from './aviso-estoque-dialog.component';
import { EditarRemedioDialogComponent } from './editar-remedio-dialog.component';
import { CompreiDialogComponent } from './comprei-dialog.component';
import { MedicamentoService } from './medicamento.service';
import { diaEHora, receitaTexto } from './receitas';
import { diasTexto, quantidadeTexto, UNIDADES } from './unidades';

/** "Até quanto tempo depois do horário ainda conta como em dia." */
const TOLERANCIAS = [
  { minutos: 15, texto: '15 minutos' },
  { minutos: 30, texto: '30 minutos' },
  { minutos: 60, texto: '1 hora' },
  { minutos: 120, texto: '2 horas' },
  { minutos: 240, texto: '4 horas' },
];
const TOLERANCIA_PADRAO = 60;

const NOMES_MOVIMENTACAO: Record<TipoMovimentacao, string> = {
  ENTRADA: 'Comprou',
  BAIXA_DOSE: 'Dose tomada',
  ESTORNO_DOSE: 'Dose desfeita',
  AJUSTE: 'Correção',
};

/** Missões F2 e F3: o detalhe de um remédio, com estoque, histórico e receitas. */
@Component({
  selector: 'app-medicamento-detalhe',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    MatButtonModule,
    MatButtonToggleModule,
    MatCardModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatSelectModule,
  ],
  templateUrl: './medicamento-detalhe.component.html',
  styleUrl: './medicamento-detalhe.component.scss',
})
export class MedicamentoDetalheComponent implements OnInit {
  private readonly medicamentos = inject(MedicamentoService);
  private readonly avisos = inject(AvisosService);
  private readonly dialogo = inject(MatDialog);
  private readonly router = inject(Router);
  private readonly fb = inject(NonNullableFormBuilder);

  /** Vem da rota /medicamentos/:id */
  readonly id = input.required<string>();

  readonly remedio = signal<Medicamento | null>(null);
  readonly estoque = signal<Estoque | null>(null);
  readonly receitas = signal<Posologia[] | null>(null);
  readonly receitasAtivas = computed(() => (this.receitas() ?? []).filter((r) => r.ativa));
  readonly receitasEncerradas = computed(() => (this.receitas() ?? []).filter((r) => !r.ativa));

  readonly quantidadeTexto = quantidadeTexto;
  readonly diasTexto = diasTexto;
  readonly diaEHora = diaEHora;
  readonly dataBr = dataBr;
  readonly NOMES_MOVIMENTACAO = NOMES_MOVIMENTACAO;
  readonly TOLERANCIAS = TOLERANCIAS;

  readonly mostrandoFormulario = signal(false);
  /** A receita que está sendo editada; null = o formulário é de receita nova. */
  readonly editando = signal<Posologia | null>(null);
  readonly enviando = signal(false);
  /** Hoje, no formato do campo de data, para não deixar escolher fim no passado. */
  readonly hoje = new Date().toLocaleDateString('sv-SE');

  // As mesmas regras do PosologiaRequest.java.
  readonly form = this.fb.group({
    tipo: ['HORARIOS_FIXOS' as TipoPosologia],
    quantidadePorDose: [1 as number | null, [Validators.required, Validators.min(0.01)]],
    horarios: this.fb.array([this.fb.control('08:00', Validators.required)]),
    intervaloHoras: [8 as number | null, [Validators.min(1), Validators.max(168)]],
    horarioInicio: ['06:00'],
    dataFim: [''],
    // Mais opções
    dataInicio: [''],
    toleranciaMinutos: [TOLERANCIA_PADRAO],
  });

  ngOnInit(): void {
    this.medicamentos.buscar(this.id()).subscribe({
      next: (m) => this.remedio.set(m),
      error: (erro) => this.avisos.erro(lerProblema(erro).mensagem),
    });
    this.carregarEstoque();
    this.carregarReceitas();
  }

  unidadeVarias(): string {
    const r = this.remedio();
    return r ? UNIDADES[r.unidade].varias : '';
  }

  receitaTexto(p: Posologia): string {
    const r = this.remedio();
    return r ? receitaTexto(p, r.unidade) : '';
  }

  editar(): void {
    const r = this.remedio();
    if (!r) {
      return;
    }
    this.dialogo
      .open<EditarRemedioDialogComponent, Medicamento, MedicamentoEdicao>(EditarRemedioDialogComponent, {
        data: r,
        width: '440px',
        maxWidth: '92vw',
      })
      .afterClosed()
      .subscribe((dados) => {
        if (!dados) {
          return;
        }
        this.medicamentos.editar(r.id, dados).subscribe({
          next: (m) => {
            this.remedio.set(m);
            this.avisos.sucesso('Remédio atualizado');
            this.carregarEstoque();
            this.carregarReceitas();
          },
          error: (erro) => this.avisos.erro(lerProblema(erro).mensagem),
        });
      });
  }

  // ---------- Estoque ----------

  mudarAviso(): void {
    const r = this.remedio();
    const e = this.estoque();
    if (!r || !e) {
      return;
    }
    this.dialogo
      .open<AvisoEstoqueDialogComponent, unknown, number>(AvisoEstoqueDialogComponent, {
        data: { dias: e.diasParaAviso },
        width: '400px',
        maxWidth: '92vw',
      })
      .afterClosed()
      .subscribe((dias) => {
        if (!dias) {
          return;
        }
        this.medicamentos.aviso(r.id, dias).subscribe({
          next: (novo) => {
            this.estoque.set(novo);
            this.avisos.sucesso('Aviso atualizado');
          },
          error: (erro) => this.avisos.erro(lerProblema(erro).mensagem),
        });
      });
  }

  comprei(): void {
    const r = this.remedio();
    if (!r) {
      return;
    }
    this.dialogo
      .open<CompreiDialogComponent, unknown, number>(CompreiDialogComponent, {
        data: { nome: r.nome, unidade: r.unidade },
        width: '400px',
        maxWidth: '92vw',
      })
      .afterClosed()
      .subscribe((quantidade) => {
        if (!quantidade) {
          return;
        }
        this.medicamentos.comprei(r.id, quantidade).subscribe({
          next: (e) => {
            this.estoque.set(e);
            this.avisos.sucesso('Estoque atualizado');
          },
          error: (erro) => this.avisos.erro(lerProblema(erro).mensagem),
        });
      });
  }

  corrigir(): void {
    const r = this.remedio();
    const e = this.estoque();
    if (!r || !e) {
      return;
    }
    this.dialogo
      .open<AjusteDialogComponent, unknown, Ajuste>(AjusteDialogComponent, {
        data: { quantidade: e.quantidade, unidade: r.unidade },
        width: '400px',
        maxWidth: '92vw',
      })
      .afterClosed()
      .subscribe((ajuste) => {
        if (!ajuste) {
          return;
        }
        this.medicamentos.ajustar(r.id, ajuste.quantidade, ajuste.motivo).subscribe({
          next: (novo) => {
            this.estoque.set(novo);
            this.avisos.sucesso('Quantidade corrigida');
          },
          error: (erro) => this.avisos.erro(lerProblema(erro).mensagem),
        });
      });
  }

  /** "+30" ou "-1" */
  sinal(quantidade: number): string {
    return (quantidade > 0 ? '+' : '') + quantidade.toLocaleString('pt-BR');
  }

  /** O histórico vem em UTC; aqui mostra no relógio do celular. */
  quando(em: string): string {
    return new Date(em).toLocaleString('pt-BR', { day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' });
  }

  // ---------- Receitas ----------

  get horarios() {
    return this.form.controls.horarios;
  }

  adicionarHorario(): void {
    this.horarios.push(this.fb.control('', Validators.required));
  }

  removerHorario(i: number): void {
    this.horarios.removeAt(i);
  }

  /** Confere só os campos do formato escolhido. */
  formularioValido(): boolean {
    const c = this.form.controls;
    if (c.quantidadePorDose.invalid) {
      return false;
    }
    if (c.tipo.value === 'INTERVALO') {
      return c.intervaloHoras.valid && c.intervaloHoras.value !== null && c.horarioInicio.value !== '';
    }
    return this.horarios.length > 0 && this.horarios.valid;
  }

  novaReceita(): void {
    this.limparFormulario();
    this.mostrandoFormulario.set(true);
  }

  /** Abre o mesmo formulário, já preenchido com a receita. */
  editarReceita(p: Posologia): void {
    this.limparFormulario();
    const hora = (h: string | null) => (h ?? '').slice(0, 5);
    this.horarios.clear();
    for (const h of p.horarios.length > 0 ? p.horarios : ['08:00']) {
      this.horarios.push(this.fb.control(hora(h), Validators.required));
    }
    this.form.patchValue({
      tipo: p.tipo,
      quantidadePorDose: p.quantidadePorDose,
      intervaloHoras: p.intervaloHoras ?? 8,
      horarioInicio: p.horarioInicio ? hora(p.horarioInicio) : '06:00',
      dataFim: p.dataFim ?? '',
      // Começo no passado não se mexe: a receita nova vale a partir de hoje.
      dataInicio: p.dataInicio > this.hoje ? p.dataInicio : '',
      toleranciaMinutos: p.toleranciaMinutos,
    });
    this.editando.set(p);
    this.mostrandoFormulario.set(true);
  }

  cancelarReceita(): void {
    this.mostrandoFormulario.set(false);
    this.limparFormulario();
  }

  /** Salva a receita nova ou a editada (o mesmo formulário serve para as duas). */
  cadastrarReceita(): void {
    if (!this.formularioValido() || this.enviando()) {
      return;
    }
    this.enviando.set(true);
    const d = this.form.getRawValue();
    const intervalo = d.tipo === 'INTERVALO';
    const dados = {
      tipo: d.tipo,
      quantidadePorDose: d.quantidadePorDose ?? 1,
      intervaloHoras: intervalo ? d.intervaloHoras : null,
      horarioInicio: intervalo ? d.horarioInicio : null,
      // Sem repetidos e em ordem: ["20:00", "08:00", "08:00"] → ["08:00", "20:00"]
      horarios: intervalo ? null : [...new Set(d.horarios)].sort(),
      dataInicio: d.dataInicio || null,
      dataFim: d.dataFim || null,
      toleranciaMinutos: d.toleranciaMinutos,
    };
    const editando = this.editando();
    const pedido = editando
      ? this.medicamentos.editarReceita(editando.id, dados)
      : this.medicamentos.criarReceita(this.id(), dados);
    pedido
      .subscribe({
        next: () => {
          this.limparFormulario();
          this.mostrandoFormulario.set(false);
          this.enviando.set(false);
          this.avisos.sucesso(
            editando ? 'Receita salva. As próximas doses já seguem a receita nova.' : 'Receita cadastrada. As doses já aparecem na tela Hoje.',
          );
          this.carregarReceitas();
          this.atualizarRemedio();
        },
        error: (erro) => {
          const problema = lerProblema(erro);
          aplicarErrosNoFormulario(this.form, problema.campos);
          this.avisos.erro(problema.mensagem);
          this.enviando.set(false);
        },
      });
  }

  private limparFormulario(): void {
    this.editando.set(null);
    this.form.reset();
    this.horarios.clear();
    this.horarios.push(this.fb.control('08:00', Validators.required));
  }

  encerrarReceita(p: Posologia): void {
    this.confirmar({
      titulo: 'Encerrar esta receita?',
      texto: 'As próximas doses desta receita somem da agenda. O que já foi registrado continua no histórico.',
      botao: 'Encerrar',
    }).subscribe((sim) => {
      if (!sim) {
        return;
      }
      this.medicamentos.encerrarReceita(p.id).subscribe({
        next: () => {
          this.avisos.sucesso('Receita encerrada');
          this.carregarReceitas();
          this.atualizarRemedio();
        },
        error: (erro) => this.avisos.erro(lerProblema(erro).mensagem),
      });
    });
  }

  // ---------- Desativar ----------

  desativar(): void {
    const r = this.remedio();
    if (!r) {
      return;
    }
    this.confirmar({
      titulo: `Parou de tomar ${r.nome}?`,
      texto: 'As receitas são encerradas e as próximas doses somem da agenda. O histórico continua guardado.',
      botao: 'Parou de tomar',
    }).subscribe((sim) => {
      if (!sim) {
        return;
      }
      this.medicamentos.desativar(r.id).subscribe({
        next: () => {
          this.avisos.sucesso('Remédio desativado');
          this.router.navigate(['/pacientes', r.pacienteId], { queryParams: { aba: 'remedios' } });
        },
        error: (erro) => this.avisos.erro(lerProblema(erro).mensagem),
      });
    });
  }

  private confirmar(dados: Confirmacao) {
    return this.dialogo
      .open<ConfirmarDialogComponent, Confirmacao, boolean>(ConfirmarDialogComponent, {
        data: dados,
        width: '400px',
        maxWidth: '92vw',
      })
      .afterClosed();
  }

  private carregarEstoque(): void {
    this.medicamentos.estoque(this.id()).subscribe({
      next: (e) => this.estoque.set(e),
      error: () => this.estoque.set(null),
    });
  }

  private carregarReceitas(): void {
    this.medicamentos.receitas(this.id()).subscribe({
      next: (r) => this.receitas.set(r),
      error: (erro) => this.avisos.erro(lerProblema(erro).mensagem),
    });
  }

  /** Com receita nova, os "dias restantes" mudam. */
  private atualizarRemedio(): void {
    this.carregarEstoque();
  }
}
