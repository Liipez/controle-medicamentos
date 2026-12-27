import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { EditarPacienteDialogComponent } from './editar-paciente-dialog.component';

describe('EditarPacienteDialogComponent', () => {
  const ref = { close: vi.fn() };

  function montar() {
    TestBed.configureTestingModule({
      imports: [EditarPacienteDialogComponent],
      providers: [
        { provide: MAT_DIALOG_DATA, useValue: { id: 'p1', nome: 'Maria', dataNascimento: '1945-03-10', observacoes: null } },
        { provide: MatDialogRef, useValue: ref },
      ],
    });
    const fixture = TestBed.createComponent(EditarPacienteDialogComponent);
    fixture.detectChanges();
    return fixture.componentInstance;
  }

  it('vem preenchido e devolve os dados limpos (vazio vira null)', () => {
    const tela = montar();
    expect(tela.form.getRawValue()).toEqual({ nome: 'Maria', dataNascimento: '1945-03-10', observacoes: '' });

    tela.form.setValue({ nome: '  Maria Souza ', dataNascimento: '', observacoes: '  ' });
    tela.salvar();

    expect(ref.close).toHaveBeenCalledWith({ nome: 'Maria Souza', dataNascimento: null, observacoes: null });
  });
});
