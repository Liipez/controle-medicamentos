import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';
import { ConvitesComponent } from './convites.component';
import { vinculo } from '../../testes/exemplos';

const CONVITE = vinculo({ id: 'v9', papel: 'FAMILIAR', status: 'PENDENTE', convidadoPor: 'João' });

describe('ConvitesComponent', () => {
  let http: HttpTestingController;

  function abrir(convites: unknown[]) {
    TestBed.configureTestingModule({
      imports: [ConvitesComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(ConvitesComponent);
    fixture.detectChanges();
    http.expectOne('/api/convites').flush(convites);
    fixture.detectChanges();
    return fixture;
  }

  it('mostra quem convidou e para qual paciente', () => {
    const fixture = abrir([CONVITE]);

    expect(fixture.nativeElement.textContent).toContain('Maria');
    expect(fixture.nativeElement.textContent).toContain('João convidou você');
  });

  it('avisa quando não tem convite', () => {
    expect(abrir([]).nativeElement.textContent).toContain('Nenhum convite');
  });

  it('aceitar leva para a página do paciente', () => {
    const fixture = abrir([CONVITE]);
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    fixture.componentInstance.aceitar(CONVITE as never);

    http.expectOne('/api/convites/v9/aceitar').flush({ ...CONVITE, status: 'ATIVO' });
    expect(navegar).toHaveBeenCalledWith(['/pacientes', 'p1']);
  });

  it('recusar tira o convite da lista', () => {
    const fixture = abrir([CONVITE]);

    fixture.componentInstance.recusar(CONVITE as never);
    http.expectOne('/api/convites/v9/recusar').flush(null);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Nenhum convite');
  });
});
