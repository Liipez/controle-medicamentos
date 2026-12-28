import { Component, computed, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { Agenda, Dose, horaDe, UnidadeMedida } from '../core/api';
import { AuthService } from '../core/auth/auth.service';
import { AvisosService } from '../core/avisos.service';
import { lerProblema } from '../core/problema';
import { AvisosCelularService } from '../conta/avisos-celular.service';
import { quantidadeTexto } from '../medicamento/unidades';
import { PacienteService } from '../paciente/paciente.service';
import { DoseService } from './dose.service';
import { proximaDose } from './proxima-dose';
import { RegistroDoseService } from './registro-dose.service';

/**
 * Modo tela grande: para quem toma os próprios remédios. Só a próxima dose, em letra grande,
 * e um botão "Tomei" que ocupa boa parte da tela. Sem menus no caminho.
 */
@Component({
  selector: 'app-tela-grande',
  imports: [RouterLink, MatButtonModule, MatIconModule],
  templateUrl: './tela-grande.component.html',
  styleUrl: './tela-grande.component.scss',
  providers: [RegistroDoseService],
})
export class TelaGrandeComponent implements OnInit {
  private readonly doses = inject(DoseService);
  private readonly pacientes = inject(PacienteService);
  private readonly registro = inject(RegistroDoseService);
  private readonly avisos = inject(AvisosService);
  private readonly auth = inject(AuthService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly celular = inject(AvisosCelularService);

  /** Já perguntamos uma vez se quer aviso no celular (neste aparelho). */
  private readonly jaPerguntou = signal(localStorage.getItem(PERGUNTADO) !== null);
  readonly perguntarAvisos = computed(() => !this.jaPerguntou() && this.celular.situacao() === 'desligado');

  /** undefined = carregando; null = esta conta não é o próprio paciente de ninguém. */
  readonly pacienteId = signal<string | null | undefined>(undefined);
  readonly agenda = signal<Agenda | null>(null);
  /** A dose que acabou de ser marcada: mostra a confirmação com o Desfazer. */
  readonly acabouDeTomar = signal<Dose | null>(null);
  /** A primeira dose de amanhã, para quando hoje já está tudo feito. */
  readonly amanha = signal<Dose | null>(null);

  readonly proxima = computed(() => proximaDose(this.agenda()?.doses ?? []));

  readonly horaDe = horaDe;
  readonly quanto = (d: Dose) => quantidadeTexto(d.quantidade, d.unidade as UnidadeMedida);

  private amanhaPedidoPara: string | null = null;

  ngOnInit(): void {
    this.pacientes.listar().subscribe({
      next: (lista) => {
        const eu = lista.find((p) => p.souEu);
        this.pacienteId.set(eu?.id ?? null);
        if (eu) {
          this.carregar();
          this.atualizarSozinho();
        }
      },
      error: (e) => {
        this.pacienteId.set(null);
        this.avisos.erro(lerProblema(e).mensagem);
      },
    });
  }

  tomar(dose: Dose): void {
    this.registro.tomar(dose, (nova) => {
      this.trocar(nova);
      this.acabouDeTomar.set(nova.status === 'TOMADA' ? nova : null);
    });
  }

  pular(dose: Dose): void {
    this.registro.pular(dose, (nova) => this.trocar(nova));
  }

  desfazer(dose: Dose): void {
    this.registro.desfazer(dose, (nova) => {
      this.trocar(nova);
      this.acabouDeTomar.set(null);
    });
  }

  ocupada(id: string): boolean {
    return this.registro.ocupada(id);
  }

  async aceitarAvisos(): Promise<void> {
    this.marcarPerguntado();
    try {
      await this.celular.ligar();
      this.avisos.sucesso('Pronto! O celular vai avisar na hora do remédio.');
    } catch (e) {
      this.avisos.erro(e instanceof Error ? e.message : 'Não foi possível ligar os avisos.');
    }
  }

  recusarAvisos(): void {
    this.marcarPerguntado();
  }

  private marcarPerguntado(): void {
    localStorage.setItem(PERGUNTADO, 'sim');
    this.jaPerguntou.set(true);
  }

  sair(): void {
    this.auth.sair();
  }

  private carregar(): void {
    const id = this.pacienteId();
    if (!id) {
      return;
    }
    this.doses.agendaDoPaciente(id, undefined).subscribe({
      next: (a) => {
        this.agenda.set(a);
        this.esconderConfirmacaoSeJaEhHora();
        this.verAmanha();
      },
      error: (e) => this.avisos.erro(lerProblema(e).mensagem),
    });
  }

  /** De minuto em minuto, e quando a pessoa volta para o app (a tela pode ter ficado aberta horas). */
  private atualizarSozinho(): void {
    const relogio = setInterval(() => this.carregar(), 60_000);
    const aoVoltar = () => {
      if (document.visibilityState === 'visible') {
        this.carregar();
      }
    };
    document.addEventListener('visibilitychange', aoVoltar);
    this.destroyRef.onDestroy(() => {
      clearInterval(relogio);
      document.removeEventListener('visibilitychange', aoVoltar);
    });
  }

  /** Chegou a hora da próxima: a confirmação da anterior sai e o Tomei da próxima aparece. */
  private esconderConfirmacaoSeJaEhHora(): void {
    const proxima = this.proxima();
    if (this.acabouDeTomar() && proxima && (proxima.atrasada || Date.parse(proxima.horario) <= Date.now())) {
      this.acabouDeTomar.set(null);
    }
  }

  /** Hoje está tudo feito: busca a primeira dose de amanhã (uma vez por dia). */
  private verAmanha(): void {
    const agenda = this.agenda();
    const id = this.pacienteId();
    if (!agenda || !id || this.proxima()) {
      return;
    }
    const dia = somarUmDia(agenda.data);
    if (this.amanhaPedidoPara === dia) {
      return;
    }
    this.amanhaPedidoPara = dia;
    this.doses.agendaDoPaciente(id, dia).subscribe({
      next: (a) => this.amanha.set([...a.doses].sort((x, y) => x.horario.localeCompare(y.horario))[0] ?? null),
      error: () => this.amanha.set(null),
    });
  }

  private trocar(nova: Dose): void {
    this.agenda.update((a) => (a ? { ...a, doses: a.doses.map((d) => (d.id === nova.id ? nova : d)) } : a));
    this.verAmanha();
  }
}

const PERGUNTADO = 'cm.avisos.perguntado';

/** "2026-12-21" → "2026-12-22" */
function somarUmDia(dia: string): string {
  const [a, m, d] = dia.split('-').map(Number);
  const amanha = new Date(a, m - 1, d + 1);
  const p = (n: number) => String(n).padStart(2, '0');
  return `${amanha.getFullYear()}-${p(amanha.getMonth() + 1)}-${p(amanha.getDate())}`;
}
