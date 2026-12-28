import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting }
  from '@angular/common/http/testing';
import {PacienteService} from './paciente.service';

describe('PacienteService', () => {
  let http: HttpTestingController;
  let service: PacienteService;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(),provideHttpClientTesting()]});
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(PacienteService);
  });
  it('listar() faz GET /api/pacientes', () => {
    service.listar().subscribe();

    expect(http.expectOne('/api/pacientes').request.method).toBe('' +
      'GET')
  });

  it('criar() faz POST /api/pacientes com dados', () => {
    const maria ={nome: "Maria Rodrigues", dataNascimento:
    '1945-03-10', observacoes: null};

    service.criar(maria).subscribe();

    const req = http.expectOne('/api/pacientes');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(maria);

  });

  it('buscar() faz GET /api/pacientes/{id}', () => {
    service.buscar('p1').subscribe();

    expect(http.expectOne('/api/pacientes/p1').request.method).toBe('GET');
  });

  it('editar manda PUT e excluir manda DELETE', () => {
    const svc = TestBed.inject(PacienteService);
    const ctrl = TestBed.inject(HttpTestingController);
    svc.editar('p1', { nome: 'Maria', dataNascimento: null, observacoes: null }).subscribe();
    const put = ctrl.expectOne('/api/pacientes/p1');
    expect(put.request.method).toBe('PUT');
    expect(put.request.body).toEqual({ nome: 'Maria', dataNascimento: null, observacoes: null });
    svc.excluir('p1').subscribe();
    expect(ctrl.expectOne('/api/pacientes/p1').request.method).toBe('DELETE');
  });
});
