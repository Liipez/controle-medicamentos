import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { PacientesComponent } from './pacientes.component';

describe('PacientesComponent', () => {
  let http: HttpTestingController;

  /** Abre a tela e responde o GET /api/pacientes com a lista dada. */
  function abrirTela(pacientes: unknown[]) {
    TestBed.configureTestingModule({
      imports: [PacientesComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(PacientesComponent);
    fixture.detectChanges();
    http.expectOne('/api/pacientes').flush(pacientes);
    fixture.detectChanges();
    return fixture;
  }

  it('mostra cada paciente com a data no formato brasileiro', () => {
    const fixture = abrirTela([
      { id: 'p1', nome: 'Maria da Silva', dataNascimento: '1945-03-10', observacoes: null },
    ]);
    const tela: HTMLElement = fixture.nativeElement;

    expect(tela.textContent).toContain('Maria da Silva');
    expect(tela.textContent).toContain('10/03/1945');
    expect(tela.querySelector('a.card-link')?.getAttribute('href')).toBe('/pacientes/p1');
  });

  it('mostra um aviso quando não tem nenhum paciente', () => {
    const fixture = abrirTela([]);

    expect(fixture.nativeElement.textContent).toContain('Nenhum paciente ainda');
  });

  it('cadastrar manda campos vazios como null e coloca o novo na lista', () => {
    const fixture = abrirTela([]);
    const tela = fixture.componentInstance;

    tela.form.setValue({ nome: '  João Pereira ', dataNascimento: '', observacoes: '' });
    tela.cadastrar();

    const req = http.expectOne('/api/pacientes');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ nome: 'João Pereira', dataNascimento: null, observacoes: null });

    req.flush({ id: 'p2', nome: 'João Pereira', dataNascimento: null, observacoes: null });
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('João Pereira');
    expect(tela.form.controls.nome.value).toBe('');
  });
});
