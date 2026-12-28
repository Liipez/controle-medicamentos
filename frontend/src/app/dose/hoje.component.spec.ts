import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { MatDialog } from '@angular/material/dialog';
import { of, Subject, throwError } from 'rxjs';
import { Agenda, Convite, Dose, Paciente, RegistroDose } from '../core/api';
import { PacienteService } from '../paciente/paciente.service';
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
  const doses = { agenda: vi.fn(), tomar: vi.fn(), pular: vi.fn(), desfazer: vi.fn(), convitesPendentes: vi.fn() };
  const avisos = { sucesso: vi.fn(), erro: vi.fn() };

  function montar(agendas: Agenda[], convites: Convite[] = [], pacientes: Partial<Paciente>[] = []) {
    doses.agenda.mockReturnValue(of(agendas));
    doses.convitesPendentes.mockReturnValue(of(convites));
    TestBed.configureTestingModule({
      imports: [HojeComponent],
      providers: [
        provideRouter([]),
        { provide: DoseService, useValue: doses },
        { provide: AvisosService, useValue: avisos },
        { provide: PacienteService, useValue: { listar: () => of(pacientes) } },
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

  // ---- desfazer e outro horário ----

  it('dose tomada ou pulada mostra Desfazer; a pendente não', () => {
    const fixture = montar([agenda('Maria', [
      dose({ id: 't', status: 'TOMADA', tomadaEm: '2026-12-21T08:05:00-03:00' }),
      dose({ id: 'p', status: 'PULADA', observacao: 'Enjoo', horario: '2026-12-21T12:00:00-03:00' }),
      dose({ id: 'a', horario: '2026-12-21T20:00:00-03:00' }),
    ])]);
    const [tomada, pulada, aTomar] = cards(fixture.nativeElement);
    expect(botao(tomada, 'Desfazer')).toBeTruthy();
    expect(botao(pulada, 'Desfazer')).toBeTruthy();
    expect(botao(aTomar, 'Desfazer')).toBeUndefined();
  });

  it('Desfazer troca o card pela versão devolvida e avisa "Desfeito."', () => {
    doses.desfazer.mockReturnValue(of({ dose: dose({ id: 't' }), estoqueRestante: 10, aviso: null }));
    const fixture = montar([agenda('Maria', [dose({ id: 't', status: 'TOMADA', tomadaEm: '2026-12-21T08:05:00-03:00' })])]);

    botao(cards(fixture.nativeElement)[0], 'Desfazer').click();
    fixture.detectChanges();

    expect(doses.desfazer).toHaveBeenCalledWith('t');
    expect(avisos.sucesso).toHaveBeenCalledWith('Desfeito.');
    expect(botao(cards(fixture.nativeElement)[0], 'Tomei')).toBeTruthy();
  });

  it('erro ao desfazer mostra a mensagem da API', () => {
    doses.desfazer.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 422, error: { detail: 'Só dá para desfazer até o fim do dia seguinte' } })),
    );
    const fixture = montar([agenda('Maria', [dose({ id: 't', status: 'TOMADA', tomadaEm: '2026-12-21T08:05:00-03:00' })])]);

    botao(cards(fixture.nativeElement)[0], 'Desfazer').click();

    expect(avisos.erro).toHaveBeenCalledWith('Só dá para desfazer até o fim do dia seguinte');
  });

  it('"Tomei em outro horário" pergunta a hora e manda tomadaEm; "Tomei" continua direto', () => {
    const fixture = montar([agenda('Maria', [dose({ id: 'a' })])]);
    const abrir = vi.spyOn(TestBed.inject(MatDialog), 'open').mockReturnValue({ afterClosed: () => of('2026-12-21T07:40:00-03:00') } as never);
    doses.tomar.mockReturnValue(of({ dose: dose({ id: 'a', status: 'TOMADA', tomadaEm: '2026-12-21T07:40:00-03:00' }), estoqueRestante: 9, aviso: null }));

    botao(cards(fixture.nativeElement)[0], 'Tomei em outro horário').click();
    expect(abrir).toHaveBeenCalledTimes(1);
    expect(doses.tomar).toHaveBeenCalledWith('a', '2026-12-21T07:40:00-03:00');
    fixture.detectChanges();
    expect(cards(fixture.nativeElement)[0].textContent).toContain('Tomada às 07:40');
  });

  it('Tomei não abre diálogo', () => {
    const fixture = montar([agenda('Maria', [dose({ id: 'a' })])]);
    const abrir = vi.spyOn(TestBed.inject(MatDialog), 'open');
    doses.tomar.mockReturnValue(of({ dose: dose({ id: 'a', status: 'TOMADA', tomadaEm: '2026-12-21T08:01:00-03:00' }), estoqueRestante: 9, aviso: null }));

    const tomei = Array.from(cards(fixture.nativeElement)[0].querySelectorAll('button')).find((b) => b.textContent?.trim() === 'Tomei')!;
    tomei.click();

    expect(abrir).not.toHaveBeenCalled();
    expect(doses.tomar).toHaveBeenCalledWith('a');
  });

  it('sem paciente nenhum, oferece cuidar dos meus remédios ou de outra pessoa', () => {
    const fixture = montar([]);
    const links = Array.from(fixture.nativeElement.querySelectorAll('a')) as HTMLAnchorElement[];

    const meus = links.find((a) => a.textContent?.includes('Cuidar dos meus remédios'));
    const outra = links.find((a) => a.textContent?.includes('Cuidar de outra pessoa'));
    expect(meus?.getAttribute('href')).toBe('/pacientes?para=mim');
    expect(outra?.getAttribute('href')).toBe('/pacientes');
  });

  it('com o próprio cadastro, mostra o link Modo tela grande', () => {
    const fixture = montar([agenda('Felipe', [])], [], [{ id: 'p1', souEu: true }]);
    const link = (Array.from(fixture.nativeElement.querySelectorAll('a')) as HTMLAnchorElement[]).find((a) =>
      a.textContent?.includes('Modo tela grande'),
    );

    expect(link?.getAttribute('href')).toBe('/tela-grande');
  });

  it('sem o próprio cadastro, não mostra o Modo tela grande', () => {
    const fixture = montar([agenda('Maria', [])], [], [{ id: 'p1', souEu: false }]);

    expect(fixture.nativeElement.textContent).not.toContain('Modo tela grande');
  });
});
