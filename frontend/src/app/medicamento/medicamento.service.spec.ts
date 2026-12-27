import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { MedicamentoService } from './medicamento.service';

describe('MedicamentoService', () => {
  let http: HttpTestingController;
  let service: MedicamentoService;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(MedicamentoService);
  });

  afterEach(() => http.verify());

  it('listar() faz GET nos remédios do paciente', () => {
    service.listar('p1').subscribe();

    expect(http.expectOne('/api/pacientes/p1/medicamentos').request.method).toBe('GET');
  });

  it('listar() pede os inativos quando pedido', () => {
    service.listar('p1', true).subscribe();

    http.expectOne('/api/pacientes/p1/medicamentos?incluirInativos=true');
  });

  it('criar() faz POST nos remédios do paciente, com os dados', () => {
    const losartana = {
      nome: 'Losartana',
      unidade: 'COMPRIMIDO' as const,
      concentracao: '50mg',
      instrucoes: null,
      estoqueInicial: 30,
    };

    service.criar('p1', losartana).subscribe();

    const req = http.expectOne('/api/pacientes/p1/medicamentos');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(losartana);
  });

  it('comprei() manda a quantidade para as entradas do estoque', () => {
    service.comprei('m1', 30).subscribe();

    const req = http.expectOne('/api/medicamentos/m1/estoque/entradas');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ quantidade: 30 });
  });

  it('ajustar() manda a quantidade e o motivo', () => {
    service.ajustar('m1', -2, 'Contei a cartela').subscribe();

    expect(http.expectOne('/api/medicamentos/m1/estoque/ajustes').request.body).toEqual({
      quantidade: -2,
      motivo: 'Contei a cartela',
    });
  });

  it('desativar() e encerrarReceita() usam POST', () => {
    service.desativar('m1').subscribe();
    service.encerrarReceita('r1').subscribe();

    expect(http.expectOne('/api/medicamentos/m1/desativar').request.method).toBe('POST');
    expect(http.expectOne('/api/posologias/r1/encerrar').request.method).toBe('POST');
  });

  it('receitas() e criarReceita() usam as posologias do remédio', () => {
    service.receitas('m1').subscribe();
    service.criarReceita('m1', {
      tipo: 'HORARIOS_FIXOS',
      quantidadePorDose: 1,
      intervaloHoras: null,
      horarioInicio: null,
      horarios: ['08:00'],
      dataInicio: null,
      dataFim: null,
      toleranciaMinutos: null,
    }).subscribe();

    const [get, post] = http.match('/api/medicamentos/m1/posologias');
    expect(get.request.method).toBe('GET');
    expect(post.request.method).toBe('POST');
  });

  it('editar(), reativar() e aviso() usam as rotas novas', () => {
    service.editar('m1', { nome: 'Losartana', unidade: 'COMPRIMIDO', principioAtivo: null, concentracao: '50mg', formaFarmaceutica: null, instrucoes: null }).subscribe();
    const put = http.expectOne('/api/medicamentos/m1');
    expect(put.request.method).toBe('PUT');
    expect(put.request.body.nome).toBe('Losartana');

    service.reativar('m1').subscribe();
    expect(http.expectOne('/api/medicamentos/m1/reativar').request.method).toBe('POST');

    service.aviso('m1', 10).subscribe();
    const aviso = http.expectOne('/api/medicamentos/m1/estoque/aviso');
    expect(aviso.request.method).toBe('PUT');
    expect(aviso.request.body).toEqual({ diasParaAviso: 10 });
  });

  it('editarReceita() faz PUT na receita', () => {
    service.editarReceita('r1', {
      tipo: 'HORARIOS_FIXOS', quantidadePorDose: 1, intervaloHoras: null, horarioInicio: null,
      horarios: ['08:00'], dataInicio: null, dataFim: null, toleranciaMinutos: 60,
    }).subscribe();
    const req = http.expectOne('/api/posologias/r1');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body.horarios).toEqual(['08:00']);
  });
});
