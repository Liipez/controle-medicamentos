import { TestBed } from '@angular/core/testing';
import { provideRouter, Router, UrlTree } from '@angular/router';
import { firstValueFrom, Observable, of, throwError } from 'rxjs';
import { Paciente } from '../api';
import { PacienteService } from '../../paciente/paciente.service';
import { inicioGuard } from './inicio.guard';

describe('inicioGuard', () => {
  async function destino(resposta: Observable<Partial<Paciente>[]>): Promise<string> {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: PacienteService, useValue: { listar: () => resposta } }],
    });
    const r = TestBed.runInInjectionContext(() => inicioGuard({} as never, {} as never)) as Observable<UrlTree>;
    return TestBed.inject(Router).serializeUrl(await firstValueFrom(r));
  }

  it('quem só é o próprio paciente vai para a tela grande', async () => {
    expect(await destino(of([{ id: 'p1', meuPapel: 'PROPRIO_PACIENTE', souEu: true }]))).toBe('/tela-grande');
  });

  it('quem cuida dos próprios remédios (responsável) vai para o Hoje', async () => {
    expect(await destino(of([{ id: 'p1', meuPapel: 'RESPONSAVEL', souEu: true }]))).toBe('/hoje');
  });

  it('próprio paciente que também cuida de alguém vai para o Hoje', async () => {
    expect(
      await destino(of([
        { id: 'p1', meuPapel: 'PROPRIO_PACIENTE', souEu: true },
        { id: 'p2', meuPapel: 'FAMILIAR', souEu: false },
      ])),
    ).toBe('/hoje');
  });

  it('sem paciente nenhum vai para o Hoje', async () => {
    expect(await destino(of([]))).toBe('/hoje');
  });

  it('se a API falhar, vai para o Hoje', async () => {
    expect(await destino(throwError(() => new Error('fora do ar')))).toBe('/hoje');
  });
});
