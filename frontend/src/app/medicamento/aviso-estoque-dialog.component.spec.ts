import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { AvisoEstoqueDialogComponent } from './aviso-estoque-dialog.component';

describe('AvisoEstoqueDialogComponent', () => {
  const ref = { close: vi.fn() };

  function montar() {
    TestBed.configureTestingModule({
      imports: [AvisoEstoqueDialogComponent],
      providers: [{ provide: MAT_DIALOG_DATA, useValue: { dias: 7 } }, { provide: MatDialogRef, useValue: ref }],
    });
    const fixture = TestBed.createComponent(AvisoEstoqueDialogComponent);
    fixture.detectChanges();
    return fixture.componentInstance;
  }

  it('aceita de 1 a 60 dias e devolve o número', () => {
    const tela = montar();
    expect(tela.dias.value).toBe(7);
    tela.dias.setValue(0);
    expect(tela.dias.valid).toBe(false);
    tela.dias.setValue(61);
    expect(tela.dias.valid).toBe(false);
    tela.dias.setValue(10);
    tela.confirmar();
    expect(ref.close).toHaveBeenCalledWith(10);
  });
});
