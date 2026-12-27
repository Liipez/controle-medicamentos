import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { Agenda, Convite, Dose } from '../core/api';
import { AvisosService } from '../core/avisos.service';
import { lerProblema } from '../core/problema';
import { DoseCardComponent, DoseDoDia } from './dose-card.component';
import { DoseService } from './dose.service';
import { PularDialogComponent } from './pular-dialog.component';

/** A tela principal: as doses do dia de todos os pacientes, com Tomei e Pulei. */
@Component({
  selector: 'app-hoje',
  imports: [RouterLink, MatButtonModule, MatCardModule, MatIconModule, MatProgressBarModule, DoseCardComponent],
  templateUrl: './hoje.component.html',
  styleUrl: './hoje.component.scss',
})
export class HojeComponent implements OnInit {
  private readonly doses = inject(DoseService);
  private readonly avisos = inject(AvisosService);
  private readonly dialogo = inject(MatDialog);

  /** null = hoje (quem decide o "hoje" é a API, no fuso do paciente). */
  readonly dataEscolhida = signal<string | null>(null);
  readonly agendas = signal<Agenda[] | null>(null);
  readonly convites = signal<Convite[]>([]);
  readonly carregando = signal(false);
  /** Ids das doses com Tomei/Pulei em andamento (evita mandar duas vezes). */
  private readonly ocupadas = signal<ReadonlySet<string>>(new Set());
  /** O "hoje" que a API respondeu (no fuso do paciente). */
  private readonly hojeDaApi = signal<string | null>(null);
  /** Número do último pedido de agenda: resposta de pedido antigo é ignorada. */
  private pedidoAtual = 0;

  /** Todas as doses do dia, de todos os pacientes: atrasadas primeiro, depois por horário. */
  readonly lista = computed<DoseDoDia[]>(() =>
    (this.agendas() ?? [])
      .flatMap((a) => a.doses.map((d) => ({ ...d, paciente: a.paciente })))
      .sort((a, b) => Number(b.atrasada) - Number(a.atrasada) || a.horario.localeCompare(b.horario)),
  );

  /** O dia mostrado no topo: o escolhido, ou o "hoje" que a API respondeu. */
  readonly dia = computed(() => this.dataEscolhida() ?? this.agendas()?.[0]?.data ?? hojeNoCelular());
  readonly diaPorExtenso = computed(() => porExtenso(this.dia()));
  readonly ehHoje = computed(() => this.dataEscolhida() === null);

  ngOnInit(): void {
    this.carregar();
    this.doses.convitesPendentes().subscribe({
      next: (c) => this.convites.set(c),
      error: () => this.convites.set([]),
    });
  }

  mudarDia(dias: number): void {
    const novo = somarDias(this.dia(), dias);
    // Voltou para o dia de hoje pelas setas: mostra "Hoje" de novo.
    this.dataEscolhida.set(novo === this.hojeDaApi() ? null : novo);
    this.carregar();
  }

  voltarParaHoje(): void {
    this.dataEscolhida.set(null);
    this.carregar();
  }

  ocupada(id: string): boolean {
    return this.ocupadas().has(id);
  }

  tomar(dose: DoseDoDia): void {
    if (!this.comecar(dose.id)) {
      return;
    }
    this.doses.tomar(dose.id).subscribe({
      next: (r) => {
        this.trocar(r.dose);
        if (r.aviso) {
          this.avisos.erro(r.aviso);
        } else {
          this.avisos.sucesso('Dose registrada');
        }
        this.terminar(dose.id);
      },
      error: (e) => {
        this.avisos.erro(lerProblema(e).mensagem);
        this.terminar(dose.id);
      },
    });
  }

  pular(dose: DoseDoDia): void {
    if (this.ocupada(dose.id)) {
      return;
    }
    this.dialogo
      .open<PularDialogComponent, unknown, string>(PularDialogComponent, { width: '400px', maxWidth: '92vw' })
      .afterClosed()
      .subscribe((motivo) => {
        if (!motivo || !this.comecar(dose.id)) {
          return;
        }
        this.doses.pular(dose.id, motivo).subscribe({
          next: (r) => {
            this.trocar(r.dose);
            this.avisos.sucesso('Dose marcada como pulada');
            this.terminar(dose.id);
          },
          error: (e) => {
            this.avisos.erro(lerProblema(e).mensagem);
            this.terminar(dose.id);
          },
        });
      });
  }

  private carregar(): void {
    // Se a pessoa trocar de dia rápido, uma resposta antiga pode chegar depois da nova.
    // Só a resposta do último pedido vale, senão apareceriam doses de outro dia.
    const pedido = ++this.pedidoAtual;
    this.carregando.set(true);
    this.doses.agenda(this.dataEscolhida() ?? undefined).subscribe({
      next: (a) => {
        if (pedido !== this.pedidoAtual) {
          return;
        }
        this.agendas.set(a);
        if (this.dataEscolhida() === null && a.length > 0) {
          this.hojeDaApi.set(a[0].data);
        }
        this.carregando.set(false);
      },
      error: (e) => {
        if (pedido !== this.pedidoAtual) {
          return;
        }
        this.avisos.erro(lerProblema(e).mensagem);
        this.carregando.set(false);
      },
    });
  }

  /** Marca a dose como ocupada. Devolve false se já estava (segundo toque). */
  private comecar(id: string): boolean {
    if (this.ocupadas().has(id)) {
      return false;
    }
    this.ocupadas.update((s) => new Set(s).add(id));
    return true;
  }

  private terminar(id: string): void {
    this.ocupadas.update((s) => {
      const novo = new Set(s);
      novo.delete(id);
      return novo;
    });
  }

  /** Troca a dose antiga pela versão que a API devolveu, sem recarregar a tela. */
  private trocar(nova: Dose): void {
    this.agendas.update((lista) =>
      (lista ?? []).map((a) => ({ ...a, doses: a.doses.map((d) => (d.id === nova.id ? nova : d)) })),
    );
  }
}

// ---- datas "2026-12-21" (só o dia, sem hora: aqui não existe problema de fuso) ----

function hojeNoCelular(): string {
  const d = new Date();
  return formatar(d);
}

function somarDias(dia: string, dias: number): string {
  const [a, m, d] = dia.split('-').map(Number);
  return formatar(new Date(a, m - 1, d + dias));
}

function formatar(d: Date): string {
  const p = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
}

function porExtenso(dia: string): string {
  const [a, m, d] = dia.split('-').map(Number);
  return new Intl.DateTimeFormat('pt-BR', { weekday: 'short', day: '2-digit', month: '2-digit' }).format(
    new Date(a, m - 1, d),
  );
}
