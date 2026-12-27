import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';
import { MatDialog } from '@angular/material/dialog';
import { of } from 'rxjs';
import { MedicamentoDetalheComponent } from './medicamento-detalhe.component';
import { remedio } from '../../testes/exemplos';

function estoque(campos: object = {}) {
  return {
    medicamentoId: 'm1', medicamento: 'Losartana', unidade: 'COMPRIMIDO', quantidade: 30, diasParaAviso: 7,
    diasRestantes: 15, estoqueBaixo: false,
    historico: [{ tipo: 'ENTRADA', quantidade: 30, observacao: null, registradaPor: 'Felipe', em: '2026-12-21T12:00:00Z' }],
    ...campos,
  };
}

function receita(campos: object = {}) {
  return {
    id: 'r1', medicamentoId: 'm1', tipo: 'HORARIOS_FIXOS', quantidadePorDose: 1, intervaloHoras: null,
    horarioInicio: null, horarios: ['08:00:00', '20:00:00'], dataInicio: '2026-12-21', dataFim: null,
    fusoHorario: 'America/Sao_Paulo', toleranciaMinutos: 30, ativa: true,
    proximasDoses: ['2026-12-22T08:00:00-03:00'], ...campos,
  };
}

describe('MedicamentoDetalheComponent', () => {
  let http: HttpTestingController;

  function abrir(receitas: unknown[] = []) {
    TestBed.configureTestingModule({
      imports: [MedicamentoDetalheComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(MedicamentoDetalheComponent);
    fixture.componentRef.setInput('id', 'm1');
    fixture.detectChanges();
    http.expectOne('/api/medicamentos/m1').flush(remedio());
    http.expectOne('/api/medicamentos/m1/estoque').flush(estoque());
    http.expectOne('/api/medicamentos/m1/posologias').flush(receitas);
    fixture.detectChanges();
    return fixture;
  }

  it('mostra o estoque, o histórico e a receita', () => {
    const fixture = abrir([receita()]);
    const texto = fixture.nativeElement.textContent;

    expect(texto).toContain('30 comprimidos');
    expect(texto).toContain('dá 15 dias');
    expect(texto).toContain('Comprou');
    expect(texto).toContain('1 comprimido às 08:00 e 20:00');
    expect(texto).toContain('uso contínuo');
    expect(texto).toContain('22/12 08:00');
  });

  it('avisa quando ainda não tem receita', () => {
    const fixture = abrir([]);

    expect(fixture.nativeElement.textContent).toContain('Sem receita');
  });

  it('cadastra receita de horários certos, em ordem e sem repetir', () => {
    const fixture = abrir([]);
    const tela = fixture.componentInstance;
    tela.horarios.at(0).setValue('20:00');
    tela.adicionarHorario();
    tela.horarios.at(1).setValue('08:00');
    tela.adicionarHorario();
    tela.horarios.at(2).setValue('08:00');

    tela.cadastrarReceita();

    const req = http.expectOne({ method: 'POST', url: '/api/medicamentos/m1/posologias' });
    expect(req.request.body).toEqual({
      tipo: 'HORARIOS_FIXOS', quantidadePorDose: 1, intervaloHoras: null, horarioInicio: null,
      horarios: ['08:00', '20:00'], dataInicio: null, dataFim: null, toleranciaMinutos: null,
    });
  });

  it('cadastra receita "de X em X horas" sem mandar a lista de horários', () => {
    const fixture = abrir([]);
    const tela = fixture.componentInstance;
    tela.form.controls.tipo.setValue('INTERVALO');
    tela.form.controls.intervaloHoras.setValue(8);
    tela.form.controls.horarioInicio.setValue('06:00');
    tela.form.controls.dataFim.setValue('2026-12-31');

    tela.cadastrarReceita();

    const req = http.expectOne({ method: 'POST', url: '/api/medicamentos/m1/posologias' });
    expect(req.request.body).toEqual({
      tipo: 'INTERVALO', quantidadePorDose: 1, intervaloHoras: 8, horarioInicio: '06:00',
      horarios: null, dataInicio: null, dataFim: '2026-12-31', toleranciaMinutos: null,
    });
  });

  it('corrigir manda a diferença e o motivo', () => {
    const fixture = abrir();
    vi.spyOn(TestBed.inject(MatDialog), 'open').mockReturnValue({
      afterClosed: () => of({ quantidade: -2, motivo: 'Contei a cartela' }),
    } as never);

    fixture.componentInstance.corrigir();

    const req = http.expectOne('/api/medicamentos/m1/estoque/ajustes');
    expect(req.request.body).toEqual({ quantidade: -2, motivo: 'Contei a cartela' });
    req.flush(estoque({ quantidade: 28 }));
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('28 comprimidos');
  });

  it('desativar pede confirmação e volta para o paciente', () => {
    const fixture = abrir();
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    vi.spyOn(TestBed.inject(MatDialog), 'open').mockReturnValue({ afterClosed: () => of(true) } as never);

    fixture.componentInstance.desativar();

    http.expectOne('/api/medicamentos/m1/desativar').flush(remedio({ ativo: false }));
    expect(navegar).toHaveBeenCalledWith(['/pacientes', 'p1'], { queryParams: { aba: 'remedios' } });
  });

  it('encerrar receita não faz nada se a pessoa desistir', () => {
    const fixture = abrir([receita()]);
    vi.spyOn(TestBed.inject(MatDialog), 'open').mockReturnValue({ afterClosed: () => of(undefined) } as never);

    fixture.componentInstance.encerrarReceita(fixture.componentInstance.receitas()![0]);

    http.expectNone('/api/posologias/r1/encerrar');
  });

  // ---- editar remédio e aviso de estoque ----

  it('mostra com quantos dias avisa e Mudar salva o número novo', () => {
    const fixture = abrir();
    expect(fixture.nativeElement.textContent).toContain('Avisa quando faltar 7 dias');
    vi.spyOn(TestBed.inject(MatDialog), 'open').mockReturnValue({ afterClosed: () => of(10) } as never);

    fixture.componentInstance.mudarAviso();
    const req = http.expectOne({ method: 'PUT', url: '/api/medicamentos/m1/estoque/aviso' });
    expect(req.request.body).toEqual({ diasParaAviso: 10 });
    req.flush(estoque({ diasParaAviso: 10 }));
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Avisa quando faltar 10 dias');
  });

  it('Editar salva o que o diálogo devolveu e mostra o nome novo', () => {
    const fixture = abrir();
    const dados = { nome: 'Losartana potássica', unidade: 'COMPRIMIDO', principioAtivo: null, concentracao: '50mg', formaFarmaceutica: null, instrucoes: 'Em jejum' };
    vi.spyOn(TestBed.inject(MatDialog), 'open').mockReturnValue({ afterClosed: () => of(dados) } as never);

    fixture.componentInstance.editar();
    const req = http.expectOne({ method: 'PUT', url: '/api/medicamentos/m1' });
    expect(req.request.body).toEqual(dados);
    req.flush(remedio({ nome: 'Losartana potássica', instrucoes: 'Em jejum' }));
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('h2').textContent).toContain('Losartana potássica');
  });
});
