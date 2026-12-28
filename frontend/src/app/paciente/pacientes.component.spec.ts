import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { PacientesComponent } from './pacientes.component';

describe('PacientesComponent', () => {
  let http: HttpTestingController;

  /** Abre a tela e responde o GET /api/pacientes com a lista dada. */
  function abrirTela(pacientes: unknown[], para?: string) {
    TestBed.configureTestingModule({
      imports: [PacientesComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(PacientesComponent);
    if (para) {
      fixture.componentRef.setInput('para', para);
    }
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

    tela.form.patchValue({ nome: '  João Pereira ', dataNascimento: '', observacoes: '' });
    tela.cadastrar();

    const req = http.expectOne('/api/pacientes');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ nome: 'João Pereira', dataNascimento: null, observacoes: null, paraMim: false });

    req.flush({ id: 'p2', nome: 'João Pereira', dataNascimento: null, observacoes: null });
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('João Pereira');
    expect(tela.form.controls.nome.value).toBe('');
  });

  const opcao = (el: HTMLElement, texto: string) =>
    Array.from(el.querySelectorAll('.de-quem button')).find((b) => b.textContent?.includes(texto)) as HTMLButtonElement;

  it('com Meus, preenche o nome da conta e manda paraMim', () => {
    const fixture = abrirTela([]);
    const el: HTMLElement = fixture.nativeElement;

    expect(el.textContent).toContain('De quem são os remédios?');
    opcao(el, 'Meus').click();
    fixture.detectChanges();
    http.expectOne('/api/usuarios/me').flush({ id: 'u1', nome: 'Felipe Souza', email: 'f@e.com', fusoHorario: 'America/Sao_Paulo' });
    fixture.detectChanges();

    expect(fixture.componentInstance.form.controls.nome.value).toBe('Felipe Souza');
    fixture.componentInstance.cadastrar();
    expect(http.expectOne('/api/pacientes').request.body).toEqual(
      expect.objectContaining({ nome: 'Felipe Souza', paraMim: true }),
    );
  });

  it('Meus não apaga um nome já digitado', () => {
    const fixture = abrirTela([]);
    fixture.componentInstance.form.controls.nome.setValue('Felipe');

    opcao(fixture.nativeElement, 'Meus').click();
    fixture.detectChanges();

    http.expectNone('/api/usuarios/me');
    expect(fixture.componentInstance.form.controls.nome.value).toBe('Felipe');
  });

  it('esconde a pergunta quando já tem o próprio cadastro', () => {
    const fixture = abrirTela([{ id: 'p1', nome: 'Felipe', dataNascimento: null, observacoes: null, souEu: true }]);

    expect(fixture.nativeElement.textContent).not.toContain('De quem são os remédios?');
  });

  it('com ?para=mim já vem marcado Meus', () => {
    const fixture = abrirTela([], 'mim');
    http.expectOne('/api/usuarios/me').flush({ id: 'u1', nome: 'Felipe', email: 'f@e.com', fusoHorario: 'America/Sao_Paulo' });

    expect(fixture.componentInstance.form.controls.paraMim.value).toBe(true);
    expect(fixture.componentInstance.form.controls.nome.value).toBe('Felipe');
  });
});
