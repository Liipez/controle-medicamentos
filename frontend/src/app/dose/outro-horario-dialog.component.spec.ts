import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { OutroHorarioDialogComponent } from './outro-horario-dialog.component';

describe('OutroHorarioDialogComponent', () => {
  const ref = { close: vi.fn() };

  function montar(horario = '2026-12-21T08:00:00-03:00') {
    TestBed.configureTestingModule({
      imports: [OutroHorarioDialogComponent],
      providers: [{ provide: MAT_DIALOG_DATA, useValue: { horario, medicamento: 'Losartana' } }, { provide: MatDialogRef, useValue: ref }],
    });
    const fixture = TestBed.createComponent(OutroHorarioDialogComponent);
    fixture.detectChanges();
    return fixture;
  }

  beforeEach(() => {
    ref.close.mockReset();
    // 21/12/2026 10:00 em São Paulo
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date('2026-12-21T13:00:00Z'));
  });

  afterEach(() => vi.useRealTimers());

  it('começa com o horário da dose', () => {
    expect(montar().componentInstance.hora.value).toBe('08:00');
  });

  it('manda a hora com o dia e o fuso do paciente (o deslocamento vem do horário da dose)', () => {
    const tela = montar().componentInstance;
    tela.hora.setValue('07:40');
    tela.confirmar();
    expect(ref.close).toHaveBeenCalledWith('2026-12-21T07:40:00-03:00');
  });

  it('não aceita hora depois de agora', () => {
    const fixture = montar();
    const tela = fixture.componentInstance;
    tela.hora.setValue('11:30');
    fixture.detectChanges();
    expect(tela.hora.hasError('futuro')).toBe(true);
    expect(fixture.nativeElement.textContent).toContain('Não dá para ser depois de agora');
    tela.confirmar();
    expect(ref.close).not.toHaveBeenCalled();
  });
});
