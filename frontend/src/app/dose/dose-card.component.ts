import { Component, computed, input, output } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { Dose, horaDe } from '../core/api';

/** Uma dose na tela Hoje. Uma dose + o nome do paciente. */
export type DoseDoDia = Dose & { paciente: string };

@Component({
  selector: 'app-dose-card',
  imports: [MatCardModule, MatButtonModule],
  templateUrl: './dose-card.component.html',
  styleUrl: './dose-card.component.scss',
})
export class DoseCardComponent {
  readonly dose = input.required<DoseDoDia>();
  /** Verdadeiro enquanto a chamada de Tomei/Pulei está em andamento. */
  readonly ocupado = input(false);

  readonly tomar = output<void>();
  readonly pular = output<void>();
  readonly outroHorario = output<void>();
  readonly desfazer = output<void>();

  readonly hora = computed(() => horaDe(this.dose().horario));
  readonly horaTomada = computed(() => {
    const t = this.dose().tomadaEm;
    return t ? horaDe(t) : '';
  });
  /** "1 comprimido", "20 gota"... a unidade vem em maiúsculas da API */
  readonly quanto = computed(() => `${this.dose().quantidade} ${this.dose().unidade.toLowerCase()}`);
  /** A cor da tarja do card: a tomar, atenção, feita ou pulada. */
  readonly situacao = computed(() => {
    const d = this.dose();
    if (d.status === 'TOMADA') return 'feita';
    if (d.status === 'PULADA') return 'pulada';
    if (d.status === 'PERDIDA' || d.atrasada) return 'atencao';
    return 'a-tomar';
  });
  /** Pendente ou perdida ainda podem ser registradas (a API aceita registrar depois). */
  readonly podeRegistrar = computed(() => ['PENDENTE', 'PERDIDA'].includes(this.dose().status));
  /** Tomada ou pulada por engano: dá para voltar atrás (a API limita até o fim do dia seguinte). */
  readonly podeDesfazer = computed(() => ['TOMADA', 'PULADA'].includes(this.dose().status));
}
