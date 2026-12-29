import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { MatDialog } from '@angular/material/dialog';
import { CalendarioComponent, corDoDia } from './calendario.component';
import { DiaDosesDialogComponent } from './dia-doses-dialog.component';

function numeros(adesao: number | null, total = 4) {
  return { total, tomadas: 0, puladas: 0, perdidas: 0, pendentes: 0, adesao };
}

function mes(ano: number, m: number, adesaoDoDia: Record<number, number | null> = {}) {
  const ultimo = new Date(ano, m, 0).getDate();
  const p = (n: number) => String(n).padStart(2, '0');
  const dias = [];
  for (let d = 1; d <= ultimo; d++) {
    const adesao = adesaoDoDia[d] ?? null;
    dias.push({ data: `${ano}-${p(m)}-${p(d)}`, numeros: adesao === null ? numeros(null, 0) : numeros(adesao) });
  }
  return { mes: `${ano}-${p(m)}`, primeiroMes: '2026-11', mesAtual: '2026-12', dias };
}

describe('corDoDia', () => {
  it('segue as faixas do calendário', () => {
    expect(corDoDia(90, false)).toBe('verde');
    expect(corDoDia(89, false)).toBe('amarelo');
    expect(corDoDia(60, false)).toBe('amarelo');
    expect(corDoDia(59, false)).toBe('vermelho');
    expect(corDoDia(null, false)).toBe('cinza');
    expect(corDoDia(100, true)).toBe('cinza');
  });
});

describe('CalendarioComponent', () => {
  let http: HttpTestingController;
  const dialogo = { open: vi.fn() };

  beforeEach(() => {
    dialogo.open.mockReset();
    // terça, 29/12/2026, 10:00 em São Paulo
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date('2026-12-29T13:00:00Z'));
  });

  afterEach(() => vi.useRealTimers());

  function abrir() {
    TestBed.configureTestingModule({
      imports: [CalendarioComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), { provide: MatDialog, useValue: dialogo }],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(CalendarioComponent);
    fixture.componentRef.setInput('pacienteId', 'p1');
    fixture.detectChanges();
    http.expectOne('/api/pacientes/p1/calendario').flush(mes(2026, 12, { 26: 85, 27: 40 }));
    fixture.detectChanges();
    return fixture;
  }

  function botao(tela: HTMLElement, rotulo: string): HTMLButtonElement {
    return tela.querySelector(`button[aria-label="${rotulo}"]`) as HTMLButtonElement;
  }

  it('começa no dia da semana certo, com domingo primeiro', () => {
    const tela: HTMLElement = abrir().nativeElement;
    // 1/12/2026 é terça: domingo e segunda ficam vazios
    const celulas = [...tela.querySelectorAll('.grade > *')];
    expect(celulas[0].classList).toContain('vazia');
    expect(celulas[1].classList).toContain('vazia');
    expect(celulas[2].textContent?.trim()).toBe('1');
    expect(tela.querySelector('.titulo')?.textContent).toContain('dezembro de 2026');
  });

  it('cada dia diz a adesão e tem a cor dela', () => {
    const tela: HTMLElement = abrir().nativeElement;
    const dia26 = tela.querySelector('[aria-label="26 de dezembro: 85% das doses tomadas"]');
    expect(dia26?.classList).toContain('amarelo');
    expect(tela.querySelector('[aria-label="27 de dezembro: 40% das doses tomadas"]')?.classList).toContain('vermelho');
    expect(tela.querySelector('[aria-label="2 de dezembro: sem doses"]')?.classList).toContain('cinza');
  });

  it('marca hoje', () => {
    const tela: HTMLElement = abrir().nativeElement;
    expect(tela.querySelector('.hoje')?.textContent?.trim()).toBe('29');
  });

  it('não passa do mês atual e volta até o primeiro mês', () => {
    const fixture = abrir();
    const tela: HTMLElement = fixture.nativeElement;
    expect(botao(tela, 'Próximo mês').disabled).toBe(true);
    expect(botao(tela, 'Mês anterior').disabled).toBe(false);

    botao(tela, 'Mês anterior').click();
    http.expectOne('/api/pacientes/p1/calendario?mes=2026-11').flush(mes(2026, 11));
    fixture.detectChanges();

    expect(tela.querySelector('.titulo')?.textContent).toContain('novembro de 2026');
    expect(botao(tela, 'Mês anterior').disabled).toBe(true);
    expect(botao(tela, 'Próximo mês').disabled).toBe(false);
  });

  it('mostra a legenda', () => {
    const texto = (abrir().nativeElement as HTMLElement).textContent;
    for (const t of ['90% ou mais', '60% a 89%', 'menos de 60%', 'sem dose ou ainda não chegou']) {
      expect(texto).toContain(t);
    }
  });

  it('tocar num dia abre as doses daquele dia', () => {
    const tela: HTMLElement = abrir().nativeElement;
    (tela.querySelector('[aria-label="26 de dezembro: 85% das doses tomadas"]') as HTMLElement).click();

    expect(dialogo.open).toHaveBeenCalledWith(DiaDosesDialogComponent, expect.objectContaining({
      data: { pacienteId: 'p1', data: '2026-12-26' },
    }));
  });

  it('dia que ainda não chegou não abre nada', () => {
    const tela: HTMLElement = abrir().nativeElement;
    const dia31 = tela.querySelector('[aria-label="31 de dezembro: ainda não chegou"]') as HTMLButtonElement;
    expect(dia31.disabled).toBe(true);
  });
});

describe('DiaDosesDialogComponent', () => {
  it('lista as doses do dia, só para ver (sem Tomei nem Pulei)', async () => {
    const { MAT_DIALOG_DATA } = await import('@angular/material/dialog');
    TestBed.configureTestingModule({
      imports: [DiaDosesDialogComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: MAT_DIALOG_DATA, useValue: { pacienteId: 'p1', data: '2026-12-26' } },
      ],
    });
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(DiaDosesDialogComponent);
    fixture.detectChanges();

    http.expectOne('/api/pacientes/p1/agenda?data=2026-12-26').flush({
      pacienteId: 'p1', paciente: 'Maria', data: '2026-12-26',
      doses: [
        { id: 'd1', medicamentoId: 'm1', medicamento: 'Losartana', concentracao: '50 mg', instrucoes: null,
          quantidade: 1, unidade: 'COMPRIMIDO', horario: '2026-12-26T08:00:00-03:00', status: 'TOMADA',
          atrasada: false, tomadaEm: '2026-12-26T08:05:00-03:00', registradaPor: 'Bia', observacao: null },
        { id: 'd2', medicamentoId: 'm1', medicamento: 'Losartana', concentracao: '50 mg', instrucoes: null,
          quantidade: 1, unidade: 'COMPRIMIDO', horario: '2026-12-26T20:00:00-03:00', status: 'PERDIDA',
          atrasada: false, tomadaEm: null, registradaPor: null, observacao: null },
      ],
    });
    fixture.detectChanges();
    const tela: HTMLElement = fixture.nativeElement;

    expect(tela.textContent).toContain('sáb., 26/12');
    expect(tela.textContent).toContain('08:00');
    expect(tela.textContent).toContain('Tomada às 08:05 por Bia');
    expect(tela.textContent).toContain('Não registrada');
    expect(tela.textContent).not.toContain('Tomei');
    expect(tela.textContent).not.toContain('Pulei');
  });
});
