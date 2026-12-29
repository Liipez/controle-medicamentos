import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { AuthService } from '../core/auth/auth.service';
import { CascaComponent } from './casca.component';

describe('CascaComponent', () => {
  let http: HttpTestingController;

  function abrir() {
    TestBed.configureTestingModule({
      imports: [CascaComponent],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { eu: () => of({ nome: 'Felipe' }), sair: vi.fn() } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(CascaComponent);
    fixture.detectChanges();
    return fixture;
  }

  function itemCompras(tela: HTMLElement): HTMLElement {
    return [...tela.querySelectorAll('nav a')].find((a) => a.textContent?.includes('Compras')) as HTMLElement;
  }

  it('o menu de baixo tem Compras entre Pacientes e Convites, com quantos remédios', () => {
    const fixture = abrir();
    const item = (n: number) => ({ medicamentoId: `m${n}`, nome: 'R', unidade: 'COMPRIMIDO', estoque: 1, diasRestantes: 1, comprar: 1, podeEditar: true });
    http.expectOne('/api/compras').flush([
      { pacienteId: 'p1', paciente: 'Maria', itens: [item(1), item(2)] },
      { pacienteId: 'p2', paciente: 'Zeca', itens: [item(3)] },
    ]);
    fixture.detectChanges();
    const tela: HTMLElement = fixture.nativeElement;

    const rotulos = [...tela.querySelectorAll('nav a span:not(.numero)')].map((s) => s.textContent?.trim());
    expect(rotulos).toEqual(['Hoje', 'Pacientes', 'Compras', 'Convites']);
    expect(itemCompras(tela).querySelector('.numero')?.textContent?.trim()).toBe('3');
  });

  it('sem nada para comprar não mostra número', () => {
    const fixture = abrir();
    http.expectOne('/api/compras').flush([]);
    fixture.detectChanges();

    expect(itemCompras(fixture.nativeElement).querySelector('.numero')).toBeNull();
  });
});
