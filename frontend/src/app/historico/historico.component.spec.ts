import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { HistoricoComponent } from './historico.component';

function evento(id: string, quando: string, frase: string) {
  return { id, quando, dia: quando.substring(0, 10), frase };
}

describe('HistoricoComponent', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    // terça, 29/12/2026, 10:00 em São Paulo
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date('2026-12-29T13:00:00Z'));
  });

  afterEach(() => vi.useRealTimers());

  function abrir() {
    TestBed.configureTestingModule({
      imports: [HistoricoComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(HistoricoComponent);
    fixture.componentRef.setInput('pacienteId', 'p1');
    fixture.detectChanges();
    return fixture;
  }

  it('agrupa por dia: Hoje, Ontem e a data', () => {
    const fixture = abrir();
    http.expectOne('/api/pacientes/p1/historico').flush({
      eventos: [
        evento('e1', '2026-12-29T08:10:00-03:00', 'Felipe marcou Tomei: Losartana 50 mg (1 comprimido)'),
        evento('e2', '2026-12-28T20:05:00-03:00', 'Bia marcou Pulei: Losartana 50 mg das 20:00 ("enjoo")'),
        evento('e3', '2026-12-25T09:00:00-03:00', 'Felipe comprou 30 comprimidos de Losartana 50 mg'),
      ],
      temMais: false,
    });
    fixture.detectChanges();
    const tela: HTMLElement = fixture.nativeElement;

    const titulos = [...tela.querySelectorAll('h3')].map((h) => h.textContent?.trim());
    expect(titulos).toEqual(['Hoje', 'Ontem', 'sex., 25/12']);
    const linhas = tela.querySelectorAll('li');
    expect(linhas.length).toBe(3);
    expect(linhas[0].textContent).toContain('08:10');
    expect(linhas[0].textContent).toContain('Felipe marcou Tomei: Losartana 50 mg (1 comprimido)');
    expect(tela.textContent).not.toContain('Ver mais');
  });

  it('"Ver mais" pede os anteriores ao último e junta no fim', () => {
    const fixture = abrir();
    http.expectOne('/api/pacientes/p1/historico').flush({
      eventos: [evento('e1', '2026-12-29T08:10:00-03:00', 'Primeiro')],
      temMais: true,
    });
    fixture.detectChanges();
    const botao = [...(fixture.nativeElement as HTMLElement).querySelectorAll('button')]
      .find((b) => b.textContent?.includes('Ver mais')) as HTMLButtonElement;
    botao.click();

    http.expectOne('/api/pacientes/p1/historico?antesDe=e1').flush({
      eventos: [evento('e2', '2026-12-29T07:00:00-03:00', 'Segundo')],
      temMais: false,
    });
    fixture.detectChanges();
    const tela: HTMLElement = fixture.nativeElement;

    expect([...tela.querySelectorAll('li')].map((l) => l.textContent)).toEqual([
      expect.stringContaining('Primeiro'),
      expect.stringContaining('Segundo'),
    ]);
    expect(tela.querySelectorAll('h3').length).toBe(1);
    expect(tela.textContent).not.toContain('Ver mais');
  });

  it('sem eventos mostra o aviso', () => {
    const fixture = abrir();
    http.expectOne('/api/pacientes/p1/historico').flush({ eventos: [], temMais: false });
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Nada aconteceu ainda.');
  });
});
