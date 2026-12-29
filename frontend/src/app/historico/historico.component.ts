import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { diaCurto, EventoHistorico, hojeNoCelular, horaDe } from '../core/api';
import { AvisosService } from '../core/avisos.service';
import { lerProblema } from '../core/problema';
import { HistoricoService } from './historico.service';

interface GrupoDoDia {
  titulo: string;
  eventos: EventoHistorico[];
}

/** Etapa 3: tudo o que aconteceu com o paciente, quem fez e quando, do mais novo para o mais antigo. */
@Component({
  selector: 'app-historico',
  imports: [MatButtonModule],
  templateUrl: './historico.component.html',
  styleUrl: './historico.component.scss',
})
export class HistoricoComponent implements OnInit {
  private readonly servico = inject(HistoricoService);
  private readonly avisos = inject(AvisosService);

  readonly pacienteId = input.required<string>();

  readonly eventos = signal<EventoHistorico[]>([]);
  readonly temMais = signal(false);
  readonly carregado = signal(false);
  readonly carregando = signal(false);

  readonly grupos = computed<GrupoDoDia[]>(() => {
    const grupos: GrupoDoDia[] = [];
    let diaAtual = '';
    for (const e of this.eventos()) {
      if (e.dia !== diaAtual) {
        diaAtual = e.dia;
        grupos.push({ titulo: tituloDoDia(e.dia), eventos: [] });
      }
      grupos[grupos.length - 1].eventos.push(e);
    }
    return grupos;
  });

  readonly horaDe = horaDe;

  ngOnInit(): void {
    this.carregar();
  }

  verMais(): void {
    const lista = this.eventos();
    this.carregar(lista[lista.length - 1]?.id);
  }

  private carregar(antesDe?: string): void {
    this.carregando.set(true);
    this.servico.listar(this.pacienteId(), antesDe).subscribe({
      next: (pagina) => {
        this.eventos.update((atuais) => (antesDe ? [...atuais, ...pagina.eventos] : pagina.eventos));
        this.temMais.set(pagina.temMais);
        this.carregado.set(true);
        this.carregando.set(false);
      },
      error: (erro) => {
        this.carregando.set(false);
        this.avisos.erro(lerProblema(erro).mensagem);
      },
    });
  }
}

/** "Hoje", "Ontem" ou "sex., 26/12". O "hoje" é o do celular. */
function tituloDoDia(dia: string): string {
  const hoje = hojeNoCelular();
  if (dia === hoje) {
    return 'Hoje';
  }
  const [a, m, d] = hoje.split('-').map(Number);
  const ontem = new Date(a, m - 1, d - 1);
  const p = (n: number) => String(n).padStart(2, '0');
  if (dia === `${ontem.getFullYear()}-${p(ontem.getMonth() + 1)}-${p(ontem.getDate())}`) {
    return 'Ontem';
  }
  return diaCurto(dia);
}
