import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { DoseService } from './dose.service';

describe('DoseService', () => {
  let http: HttpTestingController;
  let service: DoseService;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(DoseService);
  });

  it('agenda de um dia escolhido manda a data', () => {
    service.agenda('2026-12-21').subscribe();
    expect(http.expectOne('/api/agenda?data=2026-12-21').request.method).toBe('GET');
  });

  it('agenda sem data pede a de hoje (a API decide o "hoje" no fuso do paciente)', () => {
    service.agenda().subscribe();
    http.expectOne('/api/agenda');
  });

  it('tomar e pular chamam as rotas certas', () => {
    service.tomar('d1').subscribe();
    const tomar = http.expectOne('/api/doses/d1/tomar');
    expect(tomar.request.method).toBe('POST');
    expect(tomar.request.body).toEqual({});

    service.pular('d1', 'Pressão baixa').subscribe();
    expect(http.expectOne('/api/doses/d1/pular').request.body).toEqual({ motivo: 'Pressão baixa' });
  });

  it('convites pendentes', () => {
    service.convitesPendentes().subscribe();
    http.expectOne('/api/convites');
  });

  it('agendaDoPaciente pede a agenda de um paciente só', () => {
    service.agendaDoPaciente('p1').subscribe();
    http.expectOne('/api/pacientes/p1/agenda');
    service.agendaDoPaciente('p1', '2026-12-21').subscribe();
    http.expectOne('/api/pacientes/p1/agenda?data=2026-12-21');
  });

  it('tomar com outro horário manda tomadaEm; desfazer usa a rota própria', () => {
    service.tomar('d1', '2026-12-21T07:40:00-03:00').subscribe();
    expect(http.expectOne('/api/doses/d1/tomar').request.body).toEqual({ tomadaEm: '2026-12-21T07:40:00-03:00' });

    service.desfazer('d1').subscribe();
    const req = http.expectOne('/api/doses/d1/desfazer');
    expect(req.request.method).toBe('POST');
  });
});
