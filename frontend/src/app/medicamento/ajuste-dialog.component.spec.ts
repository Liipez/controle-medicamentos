import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { AjusteDialogComponent } from './ajuste-dialog.component';

describe('AjusteDialogComponent', () => {
  function abrir() {
    const fechar = vi.fn();
    TestBed.configureTestingModule({
      imports: [AjusteDialogComponent],
      providers: [
        { provide: MAT_DIALOG_DATA, useValue: { quantidade: 10, unidade: 'COMPRIMIDO' } },
        { provide: MatDialogRef, useValue: { close: fechar } },
      ],
    });
    const fixture = TestBed.createComponent(AjusteDialogComponent);
    fixture.detectChanges();
    return { tela: fixture.componentInstance, fechar };
  }

  it('devolve a diferença entre o que tem de verdade e o que o app achava', () => {
    const { tela, fechar } = abrir();
    tela.form.setValue({ real: 7.5, motivo: ' Contei a cartela ' });

    tela.confirmar();

    expect(fechar).toHaveBeenCalledWith({ quantidade: -2.5, motivo: 'Contei a cartela' });
  });

  it('não aceita motivo só com espaços', () => {
    const { tela } = abrir();
    tela.form.setValue({ real: 7, motivo: '   ' });

    expect(tela.form.invalid).toBe(true);
  });
});
