import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { VinculoService } from './vinculo.service';

describe('VinculoService', () => {
  let http: HttpTestingController;
  let service: VinculoService;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(VinculoService);
  });

  afterEach(() => http.verify());

  it('usa as rotas do VinculoController', () => {
    const permissoes = { podeEditar: false, podeRegistrarDose: true, recebeAlertas: true };

    service.doPaciente('p1').subscribe();
    service.convidar('p1', { email: 'ana@exemplo.com', papel: 'FAMILIAR', ...permissoes }).subscribe();
    service.alterarPermissoes('v1', permissoes).subscribe();
    service.remover('v1').subscribe();
    service.meusConvites().subscribe();
    service.aceitar('v1').subscribe();
    service.recusar('v1').subscribe();

    expect(http.expectOne('/api/pacientes/p1/vinculos').request.method).toBe('GET');
    expect(http.expectOne('/api/pacientes/p1/convites').request.method).toBe('POST');
    expect(http.expectOne('/api/vinculos/v1/permissoes').request.method).toBe('PUT');
    expect(http.expectOne('/api/vinculos/v1').request.method).toBe('DELETE');
    expect(http.expectOne('/api/convites').request.method).toBe('GET');
    expect(http.expectOne('/api/convites/v1/aceitar').request.method).toBe('POST');
    expect(http.expectOne('/api/convites/v1/recusar').request.method).toBe('POST');
  });
});
