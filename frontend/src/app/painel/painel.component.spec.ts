import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { PainelComponent } from './painel.component';

function numeros(adesao: number | null, tomadas = 0) {
  return { total: 10, tomadas, puladas: 1, perdidas: 1, pendentes: 0, adesao };
}

function painel(campos: object = {}) {
  return {
    pacienteId: 'p1', paciente: 'Maria', de: '2026-12-15', ate: '2026-12-21',
    geral: numeros(80, 8),
    porDia: [
      { data: '2026-12-20', numeros: numeros(100) },
      { data: '2026-12-21', numeros: numeros(null) },
    ],
    porMedicamento: [{ medicamento: 'Losartana', numeros: numeros(40) }],
    estoqueBaixo: [{ medicamentoId: 'm1', nome: 'Losartana', quantidade: 4, unidade: 'COMPRIMIDO', diasRestantes: 2 }],
    ...campos,
  };
}

describe('PainelComponent', () => {
  let http: HttpTestingController;

  function abrir() {
    TestBed.configureTestingModule({
      imports: [PainelComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(PainelComponent);
    fixture.componentRef.setInput('pacienteId', 'p1');
    fixture.detectChanges();
    return fixture;
  }

  it('mostra a adesão geral, por remédio e o que está acabando', () => {
    const fixture = abrir();
    http.expectOne('/api/pacientes/p1/painel?dias=7').flush(painel());
    fixture.detectChanges();
    const tela: HTMLElement = fixture.nativeElement;

    expect(tela.querySelector('.numero')?.textContent).toContain('80%');
    expect(tela.textContent).toContain('8 tomadas');
    expect(tela.textContent).toContain('Losartana');
    expect(tela.textContent).toContain('40%');
    expect(tela.textContent).toContain('4 comprimidos · dá 2 dias');
    expect(tela.querySelectorAll('.barra').length).toBe(2);
  });

  it('troca para 30 dias', () => {
    const fixture = abrir();
    http.expectOne('/api/pacientes/p1/painel?dias=7').flush(painel());

    fixture.componentInstance.mudarPeriodo(30);

    http.expectOne('/api/pacientes/p1/painel?dias=30');
  });

  it('classifica a adesão em boa, média e ruim', () => {
    const tela = abrir().componentInstance;

    expect(tela.faixa(numeros(90))).toBe('boa');
    expect(tela.faixa(numeros(60))).toBe('media');
    expect(tela.faixa(numeros(10))).toBe('ruim');
    expect(tela.faixa(numeros(null))).toBe('sem');
    expect(tela.porcento(numeros(null))).toBe('—');
  });

  it('baixa o PDF pela API (com o token)', () => {
    const fixture = abrir();
    http.expectOne('/api/pacientes/p1/painel?dias=7').flush(painel());
    URL.createObjectURL = vi.fn(() => 'blob:x');
    URL.revokeObjectURL = vi.fn();
    const clique = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => undefined);

    fixture.componentInstance.baixarPdf();
    const req = http.expectOne('/api/pacientes/p1/relatorio');
    expect(req.request.responseType).toBe('blob');
    req.flush(new Blob(['%PDF']));

    expect(clique).toHaveBeenCalled();
    expect(fixture.componentInstance.baixando()).toBe(false);
  });
});
