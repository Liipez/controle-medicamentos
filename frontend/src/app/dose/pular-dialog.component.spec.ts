import { TestBed } from '@angular/core/testing';
import { MatDialogRef } from '@angular/material/dialog';
import { PularDialogComponent } from './pular-dialog.component';

describe('PularDialogComponent', () => {
  it('não aceita motivo só com espaços', () => {
    TestBed.configureTestingModule({
      imports: [PularDialogComponent],
      providers: [{ provide: MatDialogRef, useValue: { close: vi.fn() } }],
    });
    const tela = TestBed.createComponent(PularDialogComponent).componentInstance;

    tela.motivo.setValue('   ');
    expect(tela.motivo.invalid).toBe(true);

    tela.motivo.setValue('pressão baixa');
    expect(tela.motivo.valid).toBe(true);
  });
});
