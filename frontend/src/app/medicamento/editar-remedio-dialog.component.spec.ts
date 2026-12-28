import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { remedio } from '../../testes/exemplos';
import { EditarRemedioDialogComponent } from './editar-remedio-dialog.component';

describe('EditarRemedioDialogComponent', () => {
  const ref = { close: vi.fn() };

  function montar() {
    TestBed.configureTestingModule({
      imports: [EditarRemedioDialogComponent],
      providers: [
        { provide: MAT_DIALOG_DATA, useValue: remedio({ instrucoes: 'Em jejum' }) },
        { provide: MatDialogRef, useValue: ref },
      ],
    });
    const fixture = TestBed.createComponent(EditarRemedioDialogComponent);
    fixture.detectChanges();
    return fixture;
  }

  it('vem preenchido; trocar a unidade avisa que o estoque não muda', () => {
    const fixture = montar();
    const tela = fixture.componentInstance;
    expect(tela.form.getRawValue()).toEqual({ nome: 'Losartana', unidade: 'COMPRIMIDO', concentracao: '50mg', instrucoes: 'Em jejum' });
    expect(fixture.nativeElement.textContent).not.toContain('A quantidade em estoque não muda');

    tela.form.controls.unidade.setValue('CAPSULA');
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('A quantidade em estoque não muda: confira depois de salvar.');
  });

  it('salvar devolve os dados limpos (vazio vira null)', () => {
    const tela = montar().componentInstance;
    tela.form.setValue({ nome: ' Losartana ', unidade: 'COMPRIMIDO', concentracao: ' ', instrucoes: '' });
    tela.salvar();
    expect(ref.close).toHaveBeenCalledWith({
      nome: 'Losartana', unidade: 'COMPRIMIDO', principioAtivo: null, concentracao: null, formaFarmaceutica: null, instrucoes: null,
    });
  });
});
