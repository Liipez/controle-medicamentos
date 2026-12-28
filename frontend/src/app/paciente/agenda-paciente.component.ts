import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { Agenda, Dose } from '../core/api';
import { AvisosService } from '../core/avisos.service';
import { lerProblema } from '../core/problema';
import { DoseCardComponent, DoseDoDia } from '../dose/dose-card.component';
import { DoseService } from '../dose/dose.service';
import { RegistroDoseService } from '../dose/registro-dose.service';

/** Aba "Hoje" da página do paciente: as doses do dia dele, com Tomei e Pulei. */
@Component({
  selector: 'app-agenda-paciente',
  imports: [MatProgressBarModule, DoseCardComponent],
  providers: [RegistroDoseService],
  template: `
    @if (carregando()) {
      <mat-progress-bar mode="indeterminate" />
    }
    @if (agenda()) {
      @for (d of lista(); track d.id) {
        <app-dose-card [dose]="d" [ocupado]="registro.ocupada(d.id)" (tomar)="tomar(d)" (pular)="pular(d)"
          (outroHorario)="outroHorario(d)" (desfazer)="desfazer(d)" />
      } @empty {
        <p class="vazio">Nenhuma dose neste dia.</p>
      }
    }
  `,
  styles: `
    .vazio { color: var(--mat-sys-on-surface-variant); }
  `,
})
export class AgendaPacienteComponent implements OnInit {
  private readonly doses = inject(DoseService);
  private readonly avisos = inject(AvisosService);
  readonly registro = inject(RegistroDoseService);

  readonly pacienteId = input.required<string>();

  readonly agenda = signal<Agenda | null>(null);
  readonly carregando = signal(false);

  /** Por horário (a string já vem no fuso do paciente, então ordenar o texto basta). */
  readonly lista = computed<DoseDoDia[]>(() => {
    const a = this.agenda();
    return a
      ? a.doses.map((d) => ({ ...d, paciente: a.paciente })).sort((x, y) => x.horario.localeCompare(y.horario))
      : [];
  });

  ngOnInit(): void {
    this.carregando.set(true);
    this.doses.agendaDoPaciente(this.pacienteId()).subscribe({
      next: (a) => {
        this.agenda.set(a);
        this.carregando.set(false);
      },
      error: (e) => {
        this.avisos.erro(lerProblema(e).mensagem);
        this.carregando.set(false);
      },
    });
  }

  tomar(dose: Dose): void {
    this.registro.tomar(dose, (nova) => this.trocar(nova));
  }

  outroHorario(dose: Dose): void {
    this.registro.outroHorario(dose, (nova) => this.trocar(nova));
  }

  desfazer(dose: Dose): void {
    this.registro.desfazer(dose, (nova) => this.trocar(nova));
  }

  pular(dose: Dose): void {
    this.registro.pular(dose, (nova) => this.trocar(nova));
  }

  private trocar(nova: Dose): void {
    this.agenda.update((a) => (a ? { ...a, doses: a.doses.map((d) => (d.id === nova.id ? nova : d)) } : a));
  }
}
