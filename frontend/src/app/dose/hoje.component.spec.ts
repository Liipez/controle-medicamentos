import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, Subject } from 'rxjs';
import { Agenda, Convite, Dose, RegistroDose } from '../core/api';
import { AvisosService } from '../core/avisos.service';
import { DoseService } from './dose.service';
import { HojeComponent } from './hoje.component';

function dose(parcial: Partial<Dose>): Dose {
  return {
    id: 'd',
    medicamentoId: 'm',
    medicamento: 'Losartana 50mg',
    concentracao: null,
    instrucoes: null,
    quantidade: 1,
    unidade: 'COMPRIMIDO',
    horario: '2026-12-21T08:00:00-03:00',
    status: 'PENDENTE',
    atrasada: false,
    tomadaEm: null,
    registradaPor: null,
    observacao: null,
    ...parcial,
  };
}

function agenda(paciente: string, doses: Dose[]): Agenda {
  return {
    pacienteId: paciente,
    paciente,
    data: '2026-12-21',
    fusoHorario: 'America/Sao_Paulo',
    resumo: { total: 0, tomadas: 0, puladas: 0, perdidas: 0, pendentes: 0, atrasadas: 0 },
    doses,
  };
}

describe('HojeComponent', () => {
  const doses = { agenda: vi.fn(), tomar: vi.fn(), pular: vi.fn(), convitesPendentes: vi.fn() };
  const avisos = { sucesso: vi.fn(), erro: vi.fn() };

  function montar(agendas: Agenda[], convites: Convite[] = []) {
    doses.agenda.mockReturnValue(of(agendas));
    doses.convitesPendentes.mockReturnValue(of(convites));
    TestBed.configureTestingModule({
      imports: [HojeComponent],
      providers: [
        provideRouter([]),
        { provide: DoseService, useValue: doses },
        { provide: AvisosService, useValue: avisos },
      ],
    });
    const fixture = TestBed.createComponent(HojeComponent);
    fixture.detectChanges();
    return fixture;
  }

  const cards = (el: HTMLElement) => Array.from(el.querySelectorAll('app-dose-card')) as HTMLElement[];
  const botao = (card: HTMLElement, texto: string) =>
    Array.from(card.querySelectorAll('button')).find((b) => b.textContent?.includes(texto)) as HTMLButtonElement;

  beforeEach(() => {
    Object.values(doses).forEach((f) => f.mockReset());
    Object.values(avisos).forEach((f) => f.mockReset());
  });

  it('dose atrasada aparece primeiro, de qualquer paciente', () => {
    const fixture = montar([
      agenda('Maria', [dose({ id: 'm20', horario: '2026-12-21T20:00:00-03:00' })]),
      agenda('João', [dose({ id: 'j08', horario: '2026-12-21T08:00:00-03:00', atrasada: true })]),
    ]);

    const [primeiro, segundo] = cards(fixture.nativeElement);
    expect(primeiro.textContent).toContain('08:00');
    expect(primeiro.textContent).toContain('atrasada');
    expect(primeiro.textContent).toContain('João');
    expect(segundo.textContent).toContain('20:00');
  });

  it('dois toques rápidos em Tomei mandam uma chamada só', () => {
    const resposta = new Subject<RegistroDose>();
    doses.tomar.mockReturnValue(resposta);
    const fixture = montar([agenda('Maria', [dose({ id: 'd1' })])]);

    const tomei = botao(cards(fixture.nativeElement)[0], 'Tomei');
    tomei.click();
    tomei.click();

    expect(doses.tomar).toHaveBeenCalledTimes(1);
  });

  it('Tomei atualiza o card para "Tomada"', () => {
    doses.tomar.mockReturnValue(
      of({
        dose: dose({ id: 'd1', status: 'TOMADA', tomadaEm: '2026-12-21T08:05:00-03:00', registradaPor: 'Felipe' }),
        estoqueRestante: 9,
        aviso: null,
      }),
    );
    const fixture = montar([agenda('Maria', [dose({ id: 'd1' })])]);

    botao(cards(fixture.nativeElement)[0], 'Tomei').click();
    fixture.detectChanges();

    expect(cards(fixture.nativeElement)[0].textContent).toContain('Tomada às 08:05 por Felipe');
    expect(avisos.sucesso).toHaveBeenCalledWith('Dose registrada');
  });

  it('estoque insuficiente: mostra o aviso da API', () => {
    doses.tomar.mockReturnValue(
      of({
        dose: dose({ id: 'd1', status: 'TOMADA', tomadaEm: '2026-12-21T08:05:00-03:00' }),
        estoqueRestante: 0,
        aviso: 'O estoque registrado não tinha o suficiente',
      }),
    );
    const fixture = montar([agenda('Maria', [dose({ id: 'd1' })])]);

    botao(cards(fixture.nativeElement)[0], 'Tomei').click();

    expect(avisos.erro).toHaveBeenCalledWith('O estoque registrado não tinha o suficiente');
  });

  it('trocar de dia rápido: resposta atrasada do dia anterior não aparece', () => {
    const fixture = montar([agenda('Maria', [])]);
    const lenta = new Subject<Agenda[]>();
    const rapida = new Subject<Agenda[]>();
    doses.agenda.mockReturnValueOnce(lenta).mockReturnValueOnce(rapida);

    fixture.componentInstance.mudarDia(1); // pede 22/12 (demora)
    fixture.componentInstance.mudarDia(1); // pede 23/12
    rapida.next([agenda('Maria', [dose({ id: 'do-dia-23', medicamento: 'Remédio do dia 23' })])]);
    lenta.next([agenda('Maria', [dose({ id: 'do-dia-22', medicamento: 'Remédio do dia 22' })])]);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Remédio do dia 23');
    expect(fixture.nativeElement.textContent).not.toContain('Remédio do dia 22');
  });

  it('sem pacientes: explica e oferece cadastrar', () => {
    const fixture = montar([]);
    expect(fixture.nativeElement.textContent).toContain('Você ainda não acompanha nenhum paciente');
    expect(fixture.nativeElement.querySelector('a[href="/pacientes"]')).toBeTruthy();
  });

  it('com pacientes mas sem doses no dia', () => {
    const fixture = montar([agenda('Maria', [])]);
    expect(fixture.nativeElement.textContent).toContain('Nenhuma dose neste dia');
  });

  it('avisa quando há convite esperando resposta', () => {
    const fixture = montar([agenda('Maria', [])], [{ id: 'c1' } as Convite]);
    expect(fixture.nativeElement.textContent).toContain('Você tem 1 convite');
  });

  it('voltar para o dia de hoje pelas setas mostra "Hoje" de novo', () => {
    const fixture = montar([agenda('Maria', [])]);
    doses.agenda.mockReturnValue(of([{ ...agenda('Maria', []), data: '2026-12-22' }]));

    fixture.componentInstance.mudarDia(1);
    fixture.componentInstance.mudarDia(-1);
    fixture.detectChanges();

    expect(fixture.componentInstance.ehHoje()).toBe(true);
    expect(fixture.nativeElement.querySelector('h2').textContent).toContain('Hoje');
  });
});
