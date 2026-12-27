import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA } from '@angular/material/dialog';
import { ExcluirPacienteDialogComponent } from './excluir-paciente-dialog.component';

describe('ExcluirPacienteDialogComponent', () => {
  function montar() {
    TestBed.configureTestingModule({
      imports: [ExcluirPacienteDialogComponent],
      providers: [{ provide: MAT_DIALOG_DATA, useValue: { nome: 'Maria da Silva' } }],
    });
    const fixture = TestBed.createComponent(ExcluirPacienteDialogComponent);
    fixture.detectChanges();
    return fixture;
  }

  const confirmar = (el: HTMLElement) =>
    Array.from(el.querySelectorAll('button')).find((b) => b.textContent?.includes('Excluir'))!;

  it('o botão fica desligado até digitar o nome do paciente', () => {
    const fixture = montar();
    expect(confirmar(fixture.nativeElement).disabled).toBe(true);

    fixture.componentInstance.nome.setValue('Maria');
    fixture.detectChanges();
    expect(confirmar(fixture.nativeElement).disabled).toBe(true);

    fixture.componentInstance.nome.setValue('  maria da SILVA ');
    fixture.detectChanges();
    expect(confirmar(fixture.nativeElement).disabled).toBe(false);
  });
});
