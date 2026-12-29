import { Component, inject, input, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { dataBr, Numeros, Painel } from '../core/api';
import { AvisosService } from '../core/avisos.service';
import { lerProblema } from '../core/problema';
import { diasTexto, quantidadeTexto } from '../medicamento/unidades';
import { CalendarioComponent } from './calendario.component';
import { PainelService } from './painel.service';

/** Missão F4: a adesão do paciente (quanto das doses foi tomado), dia a dia e por remédio. */
@Component({
  selector: 'app-painel',
  imports: [MatButtonModule, MatButtonToggleModule, MatCardModule, MatIconModule, CalendarioComponent],
  templateUrl: './painel.component.html',
  styleUrl: './painel.component.scss',
})
export class PainelComponent implements OnInit {
  private readonly servico = inject(PainelService);
  private readonly avisos = inject(AvisosService);

  readonly pacienteId = input.required<string>();

  readonly dias = signal(7);
  readonly painel = signal<Painel | null>(null);
  readonly baixando = signal(false);
  private pedidoAtual = 0;

  readonly quantidadeTexto = quantidadeTexto;
  readonly diasTexto = diasTexto;
  readonly dataBr = dataBr;

  ngOnInit(): void {
    this.carregar();
  }

  mudarPeriodo(dias: number): void {
    this.dias.set(dias);
    this.carregar();
  }

  /** 85 → "85%"; null → "—" (nenhuma dose venceu ainda) */
  porcento(n: Numeros): string {
    return n.adesao === null ? '—' : `${n.adesao}%`;
  }

  /** Altura da barra do dia, em %. Dia sem dose vencida fica com um tracinho. */
  altura(n: Numeros): number {
    return n.adesao === null ? 2 : Math.max(n.adesao, 2);
  }

  /** "2026-12-21" → "21" (o dia do mês, embaixo da barra) */
  diaDoMes(data: string): string {
    return data.substring(8, 10);
  }

  /** Cor da adesão: boa (≥ 80%), atenção (≥ 50%) ou ruim. */
  faixa(n: Numeros): string {
    if (n.adesao === null) {
      return 'sem';
    }
    return n.adesao >= 80 ? 'boa' : n.adesao >= 50 ? 'media' : 'ruim';
  }

  baixarPdf(): void {
    if (this.baixando()) {
      return;
    }
    this.baixando.set(true);
    this.servico.relatorio(this.pacienteId()).subscribe({
      next: (arquivo) => {
        const url = URL.createObjectURL(arquivo);
        const link = document.createElement('a');
        link.href = url;
        link.download = `relatorio-adesao-${this.painel()?.paciente ?? 'paciente'}.pdf`;
        link.click();
        setTimeout(() => URL.revokeObjectURL(url), 10_000);
        this.baixando.set(false);
      },
      error: () => {
        this.avisos.erro('Não foi possível gerar o relatório. Tente de novo.');
        this.baixando.set(false);
      },
    });
  }

  private carregar(): void {
    const pedido = ++this.pedidoAtual;
    this.servico.painel(this.pacienteId(), this.dias()).subscribe({
      next: (p) => {
        if (pedido === this.pedidoAtual) {
          this.painel.set(p);
        }
      },
      error: (erro) => this.avisos.erro(lerProblema(erro).mensagem),
    });
  }
}
