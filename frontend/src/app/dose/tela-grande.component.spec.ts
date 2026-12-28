import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { MatDialog } from '@angular/material/dialog';
import { of } from 'rxjs';
import { Agenda, Dose, Paciente } from '../core/api';
import { AuthService } from '../core/auth/auth.service';
import { AvisosService } from '../core/avisos.service';
import { PacienteService } from '../paciente/paciente.service';
import { DoseService } from './dose.service';
import { TelaGrandeComponent } from './tela-grande.component';
import { signal } from '@angular/core';
import { AvisosCelularService, SituacaoAvisos } from '../conta/avisos-celular.service';

function dose(parcial: Partial<Dose>): Dose {
  return {
    id: 'd', medicamentoId: 'm', medicamento: 'Losartana', concentracao: '50 mg', instrucoes: null,
    quantidade: 1, unidade: 'COMPRIMIDO', horario: '2026-12-21T08:00:00-03:00', status: 'PENDENTE',
    atrasada: false, tomadaEm: null, registradaPor: null, observacao: null, ...parcial,
  };
}

function agenda(data: string, doses: Dose[]): Agenda {
  return {
    pacienteId: 'p1', paciente: 'Maria', data, fusoHorario: 'America/Sao_Paulo',
    resumo: { total: 0, tomadas: 0, puladas: 0, perdidas: 0, pendentes: 0, atrasadas: 0 }, doses,
  };
}

describe('TelaGrandeComponent', () => {
  const doses = { agendaDoPaciente: vi.fn(), tomar: vi.fn(), pular: vi.fn(), desfazer: vi.fn() };
  const avisos = { sucesso: vi.fn(), erro: vi.fn() };
  const auth = { sair: vi.fn() };

  const celular = { situacao: signal<SituacaoAvisos>('sem-suporte'), ligar: vi.fn(async () => undefined) };

  function montar(pacientes: Partial<Paciente>[]) {
    TestBed.configureTestingModule({
      imports: [TelaGrandeComponent],
      providers: [
        provideRouter([]),
        { provide: DoseService, useValue: doses },
        { provide: AvisosService, useValue: avisos },
        { provide: AuthService, useValue: auth },
        { provide: PacienteService, useValue: { listar: () => of(pacientes) } },
        { provide: AvisosCelularService, useValue: celular },
      ],
    });
    const fixture = TestBed.createComponent(TelaGrandeComponent);
    fixture.detectChanges();
    return fixture;
  }

  const MARIA = [{ id: 'p1', nome: 'Maria', souEu: true, meuPapel: 'PROPRIO_PACIENTE' as const }];
  const botao = (el: HTMLElement, texto: string) =>
    Array.from(el.querySelectorAll('button')).find((b) => b.textContent?.includes(texto)) as HTMLButtonElement;

  beforeEach(() => {
    Object.values(doses).forEach((f) => f.mockReset());
    Object.values(avisos).forEach((f) => f.mockReset());
    localStorage.clear();
    celular.situacao.set('sem-suporte');
    celular.ligar.mockReset();
  });

  afterEach(() => vi.useRealTimers());

  it('mostra a próxima dose grande: remédio, concentração, hora e quantidade', () => {
    doses.agendaDoPaciente.mockReturnValue(of(agenda('2026-12-21', [
      dose({ id: 'a', medicamento: 'Metformina', concentracao: '850 mg', horario: '2026-12-21T20:00:00-03:00' }),
      dose({ id: 'b', instrucoes: 'Em jejum' }),
    ])));
    const el: HTMLElement = montar(MARIA).nativeElement;

    expect(doses.agendaDoPaciente).toHaveBeenCalledWith('p1', undefined);
    const principal = el.querySelector('.proxima') as HTMLElement;
    expect(principal.textContent).toContain('Losartana');
    expect(principal.textContent).toContain('50 mg');
    expect(principal.textContent).toContain('08:00');
    expect(principal.textContent).toContain('1 comprimido');
    expect(principal.textContent).toContain('Em jejum');
  });

  it('Tomei registra e mostra a hora, o Desfazer e a próxima', () => {
    doses.agendaDoPaciente.mockReturnValue(of(agenda('2026-12-21', [
      dose({ id: 'b' }),
      dose({ id: 'a', medicamento: 'Metformina', horario: '2026-12-21T20:00:00-03:00' }),
    ])));
    doses.tomar.mockReturnValue(of({
      dose: dose({ id: 'b', status: 'TOMADA', tomadaEm: '2026-12-21T08:05:00-03:00' }), aviso: null,
    }));
    const fixture = montar(MARIA);
    const el: HTMLElement = fixture.nativeElement;

    botao(el, 'Tomei').click();
    fixture.detectChanges();

    expect(doses.tomar).toHaveBeenCalledWith('b');
    expect(el.textContent).toContain('Tomada às 08:05');
    expect(botao(el, 'Desfazer')).toBeTruthy();
    expect(el.textContent).toContain('Próxima: Metformina às 20:00');
  });

  it('Desfazer volta a mostrar a dose para tomar', () => {
    doses.agendaDoPaciente.mockReturnValue(of(agenda('2026-12-21', [dose({ id: 'b' })])));
    doses.tomar.mockReturnValue(of({ dose: dose({ id: 'b', status: 'TOMADA', tomadaEm: '2026-12-21T08:05:00-03:00' }), aviso: null }));
    doses.desfazer.mockReturnValue(of({ dose: dose({ id: 'b' }), aviso: null }));
    const fixture = montar(MARIA);
    const el: HTMLElement = fixture.nativeElement;

    botao(el, 'Tomei').click();
    fixture.detectChanges();
    botao(el, 'Desfazer').click();
    fixture.detectChanges();

    expect(doses.desfazer).toHaveBeenCalledWith('b');
    expect(botao(el, 'Tomei')).toBeTruthy();
    expect(el.textContent).not.toContain('Tomada às');
  });

  it('Pulei pergunta o motivo', () => {
    doses.agendaDoPaciente.mockReturnValue(of(agenda('2026-12-21', [dose({ id: 'b' })])));
    const fixture = montar(MARIA);
    const abrir = vi.spyOn(TestBed.inject(MatDialog), 'open').mockReturnValue({ afterClosed: () => of(undefined) } as never);

    botao(fixture.nativeElement, 'Pulei').click();

    expect(abrir).toHaveBeenCalled();
  });

  it('sem dose pendente: Tudo certo por hoje e a primeira de amanhã', () => {
    doses.agendaDoPaciente.mockImplementation((_id: string, data?: string) =>
      of(data === '2026-12-22'
        ? agenda('2026-12-22', [
            dose({ id: 'n', medicamento: 'Metformina', horario: '2026-12-22T20:00:00-03:00' }),
            dose({ id: 'm', horario: '2026-12-22T08:00:00-03:00' }),
          ])
        : agenda('2026-12-21', [dose({ id: 'b', status: 'TOMADA', tomadaEm: '2026-12-21T08:01:00-03:00' })])),
    );
    const el: HTMLElement = montar(MARIA).nativeElement;

    expect(el.textContent).toContain('Tudo certo por hoje');
    expect(doses.agendaDoPaciente).toHaveBeenCalledWith('p1', '2026-12-22');
    expect(el.textContent).toContain('Amanhã: Losartana às 08:00');
  });

  it('sem dose hoje nem amanhã, só o Tudo certo', () => {
    doses.agendaDoPaciente.mockImplementation((_id: string, data?: string) => of(agenda(data ?? '2026-12-21', [])));
    const el: HTMLElement = montar(MARIA).nativeElement;

    expect(el.textContent).toContain('Tudo certo por hoje');
    expect(el.textContent).not.toContain('Amanhã:');
  });

  it('sem o próprio cadastro, explica e manda para o Hoje', () => {
    const el: HTMLElement = montar([{ id: 'p9', souEu: false, meuPapel: 'FAMILIAR' }]).nativeElement;

    expect(el.textContent).toContain('Esta tela é para quem toma os próprios remédios.');
    expect(el.querySelector('a[href="/hoje"]')).toBeTruthy();
    expect(doses.agendaDoPaciente).not.toHaveBeenCalled();
  });

  it('tem Ver o dia todo, Minha conta e Sair', () => {
    doses.agendaDoPaciente.mockReturnValue(of(agenda('2026-12-21', [])));
    const fixture = montar(MARIA);
    const el: HTMLElement = fixture.nativeElement;

    expect(el.querySelector('a[href="/hoje"]')?.textContent).toContain('Ver o dia todo');
    expect(el.querySelector('a[href="/conta"]')?.textContent).toContain('Minha conta');
    botao(el, 'Sair').click();
    expect(auth.sair).toHaveBeenCalled();
  });

  it('atualiza a cada minuto e quando o app volta para a frente', () => {
    vi.useFakeTimers();
    doses.agendaDoPaciente.mockReturnValue(of(agenda('2026-12-21', [dose({ id: 'b' })])));
    montar(MARIA);
    expect(doses.agendaDoPaciente).toHaveBeenCalledTimes(1);

    vi.advanceTimersByTime(60_000);
    expect(doses.agendaDoPaciente).toHaveBeenCalledTimes(2);

    document.dispatchEvent(new Event('visibilitychange'));
    expect(doses.agendaDoPaciente).toHaveBeenCalledTimes(3);
  });

  it('na primeira vez, pergunta se quer receber aviso na hora do remédio', async () => {
    celular.situacao.set('desligado');
    doses.agendaDoPaciente.mockReturnValue(of(agenda('2026-12-21', [dose({ id: 'b' })])));
    const fixture = montar(MARIA);
    const el: HTMLElement = fixture.nativeElement;
    expect(el.textContent).toContain('Receber aviso na hora do remédio?');

    botao(el, 'Sim').click();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(celular.ligar).toHaveBeenCalled();
    expect(el.textContent).not.toContain('Receber aviso na hora do remédio?');
    expect(localStorage.getItem('cm.avisos.perguntado')).toBe('sim');
  });

  it('Agora não guarda a resposta e não pergunta de novo', () => {
    celular.situacao.set('desligado');
    doses.agendaDoPaciente.mockReturnValue(of(agenda('2026-12-21', [dose({ id: 'b' })])));
    const fixture = montar(MARIA);

    botao(fixture.nativeElement, 'Agora não').click();
    fixture.detectChanges();

    expect(celular.ligar).not.toHaveBeenCalled();
    expect(fixture.nativeElement.textContent).not.toContain('Receber aviso na hora do remédio?');
    expect(localStorage.getItem('cm.avisos.perguntado')).toBe('sim');
  });

  it('não pergunta se já perguntou, ou se os avisos já estão ligados', () => {
    localStorage.setItem('cm.avisos.perguntado', 'sim');
    celular.situacao.set('desligado');
    doses.agendaDoPaciente.mockReturnValue(of(agenda('2026-12-21', [dose({ id: 'b' })])));
    expect(montar(MARIA).nativeElement.textContent).not.toContain('Receber aviso na hora do remédio?');

    TestBed.resetTestingModule();
    localStorage.clear();
    celular.situacao.set('ligado');
    expect(montar(MARIA).nativeElement.textContent).not.toContain('Receber aviso na hora do remédio?');
  });
});
