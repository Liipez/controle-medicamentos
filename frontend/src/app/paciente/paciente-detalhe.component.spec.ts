import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';
import { MatDialog } from '@angular/material/dialog';
import { of } from 'rxjs';
import { Paciente } from '../core/api';
import { PacienteDetalheComponent } from './paciente-detalhe.component';

function paciente(parcial: Partial<Paciente> = {}): Paciente {
  return {
    id: 'p1',
    nome: 'Maria da Silva',
    dataNascimento: '1945-03-10',
    observacoes: null,
    meuPapel: 'RESPONSAVEL',
    podeEditar: true,
    podeRegistrarDose: true,
    souEu: false,
    temAcessoProprio: false,
    ...parcial,
  };
}

describe('PacienteDetalheComponent', () => {
  const dialogo = { open: vi.fn() };

  async function montar(p: Paciente, aba?: string) {
    TestBed.configureTestingModule({
      imports: [PacienteDetalheComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: MatDialog, useValue: dialogo },
      ],
    });
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(PacienteDetalheComponent);
    fixture.componentRef.setInput('id', 'p1');
    if (aba) {
      fixture.componentRef.setInput('aba', aba);
    }
    fixture.detectChanges();
    await fixture.whenStable();
    http.expectOne('/api/pacientes/p1').flush(p);
    fixture.detectChanges();
    return { fixture, http };
  }

  const botoes = (el: HTMLElement) => Array.from(el.querySelectorAll('button')).map((b) => b.textContent?.trim());

  beforeEach(() => dialogo.open.mockReset());

  it('mostra o nome do paciente e abre na aba Hoje, com as doses do dia dele', async () => {
    const { fixture, http } = await montar(paciente());
    http.expectOne('/api/pacientes/p1/agenda').flush({
      pacienteId: 'p1',
      paciente: 'Maria da Silva',
      data: '2026-12-21',
      fusoHorario: 'America/Sao_Paulo',
      resumo: { total: 0, tomadas: 0, puladas: 0, perdidas: 0, pendentes: 0, atrasadas: 0 },
      doses: [],
    });
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Maria da Silva');
    expect(fixture.nativeElement.textContent).toContain('10/03/1945');
    expect(fixture.nativeElement.textContent).toContain('Nenhuma dose neste dia.');
  });

  it('abre na aba pedida em ?aba=', () => {
    TestBed.configureTestingModule({
      imports: [PacienteDetalheComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    const fixture = TestBed.createComponent(PacienteDetalheComponent);
    fixture.componentRef.setInput('id', 'p1');
    fixture.componentRef.setInput('aba', 'pessoas');
    expect(fixture.componentInstance.indiceAba()).toBe(3);
    fixture.componentRef.setInput('aba', 'remedios');
    expect(fixture.componentInstance.indiceAba()).toBe(1);
  });

  it('o responsável vê Editar e Excluir paciente', async () => {
    const { fixture } = await montar(paciente(), 'pessoas');
    expect(botoes(fixture.nativeElement)).toEqual(expect.arrayContaining(['editEditar', 'deleteExcluir paciente']));
  });

  it('quem pode editar mas não é responsável vê só Editar', async () => {
    const { fixture } = await montar(paciente({ meuPapel: 'CUIDADOR', podeEditar: true }), 'pessoas');
    const lista = botoes(fixture.nativeElement);
    expect(lista).toContain('editEditar');
    expect(lista).not.toContain('deleteExcluir paciente');
  });

  it('quem não pode editar não vê nenhum dos dois', async () => {
    const { fixture } = await montar(paciente({ meuPapel: 'FAMILIAR', podeEditar: false }), 'pessoas');
    const lista = botoes(fixture.nativeElement);
    expect(lista).not.toContain('editEditar');
    expect(lista).not.toContain('deleteExcluir paciente');
  });

  it('editar: salva o que o diálogo devolveu e mostra o nome novo', async () => {
    const { fixture, http } = await montar(paciente(), 'pessoas');
    dialogo.open.mockReturnValue({ afterClosed: () => of({ nome: 'Maria Souza', dataNascimento: null, observacoes: null }) });

    fixture.componentInstance.editar();
    const put = http.expectOne((r) => r.method === 'PUT' && r.url === '/api/pacientes/p1');
    expect(put.request.body).toEqual({ nome: 'Maria Souza', dataNascimento: null, observacoes: null });
    put.flush(paciente({ nome: 'Maria Souza', dataNascimento: null }));
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('h2').textContent).toContain('Maria Souza');
  });

  it('excluir: depois de confirmar, apaga e volta para /pacientes', async () => {
    const { fixture, http } = await montar(paciente(), 'pessoas');
    dialogo.open.mockReturnValue({ afterClosed: () => of(true) });
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

    fixture.componentInstance.excluir();
    http.expectOne((r) => r.method === 'DELETE' && r.url === '/api/pacientes/p1').flush(null);

    expect(navegar).toHaveBeenCalledWith('/pacientes');
  });
});
