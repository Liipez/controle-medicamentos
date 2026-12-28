import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { Agenda, Dose } from '../core/api';
import { AvisosService } from '../core/avisos.service';
import { DoseService } from '../dose/dose.service';
import { AgendaPacienteComponent } from './agenda-paciente.component';

function dose(parcial: Partial<Dose>): Dose {
  return {
    id: 'd', medicamentoId: 'm', medicamento: 'Losartana 50mg', concentracao: null, instrucoes: null,
    quantidade: 1, unidade: 'COMPRIMIDO', horario: '2026-12-21T08:00:00-03:00', status: 'PENDENTE',
    atrasada: false, tomadaEm: null, registradaPor: null, observacao: null, ...parcial,
  };
}

const agenda = (doses: Dose[]): Agenda => ({
  pacienteId: 'p1', paciente: 'Maria', data: '2026-12-21', fusoHorario: 'America/Sao_Paulo',
  resumo: { total: 0, tomadas: 0, puladas: 0, perdidas: 0, pendentes: 0, atrasadas: 0 }, doses,
});

describe('AgendaPacienteComponent', () => {
  const doses = { agendaDoPaciente: vi.fn(), tomar: vi.fn(), pular: vi.fn() };
  const avisos = { sucesso: vi.fn(), erro: vi.fn() };

  function montar(a: Agenda) {
    doses.agendaDoPaciente.mockReturnValue(of(a));
    TestBed.configureTestingModule({
      imports: [AgendaPacienteComponent],
      providers: [{ provide: DoseService, useValue: doses }, { provide: AvisosService, useValue: avisos }],
    });
    const fixture = TestBed.createComponent(AgendaPacienteComponent);
    fixture.componentRef.setInput('pacienteId', 'p1');
    fixture.detectChanges();
    return fixture;
  }

  beforeEach(() => Object.values(doses).forEach((f) => f.mockReset()));

  it('mostra as doses do dia do paciente por horário', () => {
    const fixture = montar(agenda([
      dose({ id: 'b', medicamento: 'Metformina', horario: '2026-12-21T20:00:00-03:00' }),
      dose({ id: 'a', medicamento: 'Losartana', horario: '2026-12-21T08:00:00-03:00' }),
    ]));
    expect(doses.agendaDoPaciente).toHaveBeenCalledWith('p1');
    const cards = fixture.nativeElement.querySelectorAll('app-dose-card');
    expect(cards.length).toBe(2);
    expect(cards[0].textContent).toContain('Losartana');
    expect(cards[0].textContent).toContain('08:00');
  });

  it('Tomei funciona igual à tela Hoje', () => {
    const fixture = montar(agenda([dose({ id: 'a' })]));
    doses.tomar.mockReturnValue(of({ dose: dose({ id: 'a', status: 'TOMADA', tomadaEm: '2026-12-21T11:05:00Z' }), estoqueRestante: 9, aviso: null }));

    const botao = Array.from(fixture.nativeElement.querySelectorAll('button') as NodeListOf<HTMLButtonElement>).find((b) => b.textContent?.includes('Tomei'))!;
    botao.click();
    fixture.detectChanges();

    expect(doses.tomar).toHaveBeenCalledWith('a');
    expect(avisos.sucesso).toHaveBeenCalledWith('Dose registrada');
    expect(fixture.componentInstance.agenda()?.doses[0].status).toBe('TOMADA');
  });

  it('sem doses, avisa', () => {
    const fixture = montar(agenda([]));
    expect(fixture.nativeElement.textContent).toContain('Nenhuma dose neste dia.');
  });
});
