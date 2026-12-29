import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { Calendario, hojeNoCelular, Numeros } from '../core/api';
import { AvisosService } from '../core/avisos.service';
import { lerProblema } from '../core/problema';
import { DiaDoses, DiaDosesDialogComponent } from './dia-doses-dialog.component';
import { PainelService } from './painel.service';

export type CorDoDia = 'verde' | 'amarelo' | 'vermelho' | 'cinza';

/** Verde ≥ 90, amarelo 60–89, vermelho < 60; cinza sem dose vencida ou dia que ainda não chegou. */
export function corDoDia(adesao: number | null, futuro: boolean): CorDoDia {
  if (futuro || adesao === null) {
    return 'cinza';
  }
  return adesao >= 90 ? 'verde' : adesao >= 60 ? 'amarelo' : 'vermelho';
}

const MESES = [
  'janeiro', 'fevereiro', 'março', 'abril', 'maio', 'junho',
  'julho', 'agosto', 'setembro', 'outubro', 'novembro', 'dezembro',
];

interface Celula {
  data: string;
  dia: number;
  cor: CorDoDia;
  futuro: boolean;
  hoje: boolean;
  rotulo: string;
}

/** Etapa 3: o mês inteiro, cada dia pintado pela adesão. Tocar num dia mostra as doses dele. */
@Component({
  selector: 'app-calendario',
  imports: [MatButtonModule, MatIconModule],
  templateUrl: './calendario.component.html',
  styleUrl: './calendario.component.scss',
})
export class CalendarioComponent implements OnInit {
  private readonly servico = inject(PainelService);
  private readonly avisos = inject(AvisosService);
  private readonly dialogo = inject(MatDialog);

  readonly pacienteId = input.required<string>();

  readonly calendario = signal<Calendario | null>(null);
  private pedidoAtual = 0;

  readonly semana = ['D', 'S', 'T', 'Q', 'Q', 'S', 'S'];

  readonly titulo = computed(() => {
    const c = this.calendario();
    if (!c) {
      return '';
    }
    const [a, m] = c.mes.split('-').map(Number);
    return `${MESES[m - 1]} de ${a}`;
  });

  /** Quantas casas vazias antes do dia 1 (domingo primeiro). */
  readonly vazias = computed(() => {
    const c = this.calendario();
    if (!c) {
      return [];
    }
    const [a, m] = c.mes.split('-').map(Number);
    return Array.from({ length: new Date(a, m - 1, 1).getDay() });
  });

  readonly celulas = computed<Celula[]>(() => {
    const c = this.calendario();
    if (!c) {
      return [];
    }
    const hoje = hojeNoCelular();
    return c.dias.map((d) => {
      const futuro = d.data > hoje;
      const dia = Number(d.data.substring(8, 10));
      const mes = MESES[Number(d.data.substring(5, 7)) - 1];
      return {
        data: d.data,
        dia,
        futuro,
        hoje: d.data === hoje,
        cor: corDoDia(d.numeros.adesao, futuro),
        rotulo: `${dia} de ${mes}: ${futuro ? 'ainda não chegou' : textoDoDia(d.numeros)}`,
      };
    });
  });

  readonly podeVoltar = computed(() => {
    const c = this.calendario();
    return !!c && c.mes > c.primeiroMes;
  });

  readonly podeAvancar = computed(() => {
    const c = this.calendario();
    return !!c && c.mes < c.mesAtual;
  });

  ngOnInit(): void {
    this.carregar();
  }

  mudarMes(passo: number): void {
    const c = this.calendario();
    if (!c) {
      return;
    }
    const [a, m] = c.mes.split('-').map(Number);
    const novo = new Date(a, m - 1 + passo, 1);
    this.carregar(`${novo.getFullYear()}-${String(novo.getMonth() + 1).padStart(2, '0')}`);
  }

  abrirDia(celula: Celula): void {
    if (celula.futuro) {
      return;
    }
    this.dialogo.open<DiaDosesDialogComponent, DiaDoses>(DiaDosesDialogComponent, {
      data: { pacienteId: this.pacienteId(), data: celula.data },
      width: '440px',
      maxWidth: '92vw',
    });
  }

  private carregar(mes?: string): void {
    const pedido = ++this.pedidoAtual;
    this.servico.calendario(this.pacienteId(), mes).subscribe({
      next: (c) => {
        if (pedido === this.pedidoAtual) {
          this.calendario.set(c);
        }
      },
      error: (erro) => this.avisos.erro(lerProblema(erro).mensagem),
    });
  }
}

function textoDoDia(n: Numeros): string {
  if (n.adesao !== null) {
    return `${n.adesao}% das doses tomadas`;
  }
  return n.total === 0 ? 'sem doses' : 'nenhuma dose venceu ainda';
}
