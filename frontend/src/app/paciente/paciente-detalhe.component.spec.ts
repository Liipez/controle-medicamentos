import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { PacienteDetalheComponent } from './paciente-detalhe.component';

describe('PacienteDetalheComponent', () => {
  it('mostra o nome do paciente e abre na aba Remédios', async () => {
    TestBed.configureTestingModule({
      imports: [PacienteDetalheComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(PacienteDetalheComponent);
    fixture.componentRef.setInput('id', 'p1');
    fixture.detectChanges();
    await fixture.whenStable();

    http.expectOne('/api/pacientes/p1').flush({ id: 'p1', nome: 'Maria da Silva', dataNascimento: '1945-03-10', observacoes: null });
    http.expectOne('/api/pacientes/p1/medicamentos').flush([]);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Maria da Silva');
    expect(fixture.nativeElement.textContent).toContain('10/03/1945');
    expect(fixture.nativeElement.textContent).toContain('Nenhum remédio cadastrado ainda.');
  });

  it('abre na aba pedida em ?aba=', () => {
    TestBed.configureTestingModule({
      imports: [PacienteDetalheComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    const fixture = TestBed.createComponent(PacienteDetalheComponent);
    fixture.componentRef.setInput('id', 'p1');
    fixture.componentRef.setInput('aba', 'pessoas');

    expect(fixture.componentInstance.indiceAba()).toBe(2);
  });
});
