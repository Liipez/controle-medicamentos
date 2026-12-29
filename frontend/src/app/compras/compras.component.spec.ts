import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { MatDialog } from '@angular/material/dialog';
import { of } from 'rxjs';
import { CompreiDialogComponent } from '../medicamento/comprei-dialog.component';
import { ComprasComponent } from './compras.component';

function lista() {
  return [
    {
      pacienteId: 'p1', paciente: 'Dona Maria',
      itens: [
        { medicamentoId: 'm1', nome: 'Losartana 50 mg', unidade: 'COMPRIMIDO', estoque: 3, diasRestantes: 3, comprar: 60, podeEditar: true },
      ],
    },
    {
      pacienteId: 'p2', paciente: 'Zeca',
      itens: [
        { medicamentoId: 'm2', nome: 'Insulina', unidade: 'APLICACAO', estoque: 0, diasRestantes: 0, comprar: 30, podeEditar: false },
      ],
    },
  ];
}

describe('ComprasComponent', () => {
  let http: HttpTestingController;
  const dialogo = { open: vi.fn() };

  function abrir() {
    dialogo.open.mockReset();
    TestBed.configureTestingModule({
      imports: [ComprasComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), { provide: MatDialog, useValue: dialogo }],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(ComprasComponent);
    fixture.detectChanges();
    return fixture;
  }

  function botoes(tela: HTMLElement, texto: string) {
    return [...tela.querySelectorAll('button, a')].filter((b) => b.textContent?.includes(texto)) as HTMLElement[];
  }

  it('agrupa por paciente e diz quanto comprar', () => {
    const fixture = abrir();
    http.expectOne('/api/compras').flush(lista());
    fixture.detectChanges();
    const tela: HTMLElement = fixture.nativeElement;

    expect([...tela.querySelectorAll('h3')].map((h) => h.textContent?.trim())).toEqual(['Dona Maria', 'Zeca']);
    expect(tela.textContent).toContain('acaba em 3 dias');
    expect(tela.textContent).toContain('acabou');
    expect(tela.textContent).toContain('Comprar 60 comprimidos (para 30 dias)');
  });

  it('"Comprei" só para quem pode editar, e recarrega depois', () => {
    const fixture = abrir();
    http.expectOne('/api/compras').flush(lista());
    fixture.detectChanges();
    const tela: HTMLElement = fixture.nativeElement;
    expect(botoes(tela, 'Comprei').length).toBe(1);

    dialogo.open.mockReturnValue({ afterClosed: () => of(60) });
    botoes(tela, 'Comprei')[0].click();

    expect(dialogo.open).toHaveBeenCalledWith(CompreiDialogComponent, expect.objectContaining({
      data: { nome: 'Losartana 50 mg', unidade: 'COMPRIMIDO' },
    }));
    const entrada = http.expectOne('/api/medicamentos/m1/estoque/entradas');
    expect(entrada.request.body).toEqual({ quantidade: 60 });
    entrada.flush({});
    http.expectOne('/api/compras').flush([]);
  });

  it('o botão do WhatsApp leva o texto da lista', () => {
    const fixture = abrir();
    http.expectOne('/api/compras').flush(lista());
    fixture.detectChanges();
    const link = botoes(fixture.nativeElement, 'Mandar no WhatsApp')[0] as HTMLAnchorElement;

    expect(link.href.startsWith('https://wa.me/?text=')).toBe(true);
    expect(decodeURIComponent(link.href.substring('https://wa.me/?text='.length))).toContain(
      'Dona Maria\n- Losartana 50 mg: 60 comprimidos (acaba em 3 dias)',
    );
  });

  it('lista vazia: aviso e sem WhatsApp', () => {
    const fixture = abrir();
    http.expectOne('/api/compras').flush([]);
    fixture.detectChanges();
    const tela: HTMLElement = fixture.nativeElement;

    expect(tela.textContent).toContain('Nada para comprar nesta semana.');
    expect(botoes(tela, 'Mandar no WhatsApp').length).toBe(0);
  });
});
