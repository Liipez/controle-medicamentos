import { Dose } from '../core/api';
import { proximaDose } from './proxima-dose';

const d = (id: string, horario: string, extra: Partial<Dose> = {}) =>
  ({ id, horario: `2026-12-21T${horario}:00-03:00`, status: 'PENDENTE', atrasada: false, ...extra }) as Dose;

describe('proximaDose', () => {
  it('ignora as já tomadas, puladas e perdidas', () => {
    const doses = [
      d('a', '08:00', { status: 'TOMADA' }),
      d('b', '09:00', { status: 'PULADA' }),
      d('c', '10:00', { status: 'PERDIDA' }),
      d('e', '20:00'),
    ];
    expect(proximaDose(doses)?.id).toBe('e');
  });

  it('atrasada vem antes, mesmo com horário maior', () => {
    expect(proximaDose([d('cedo', '07:00'), d('atrasada', '12:00', { atrasada: true })])?.id).toBe('atrasada');
  });

  it('entre pendentes, a de horário menor', () => {
    expect(proximaDose([d('tarde', '20:00'), d('manha', '08:00')])?.id).toBe('manha');
  });

  it('sem pendente, null', () => {
    expect(proximaDose([d('a', '08:00', { status: 'TOMADA' })])).toBeNull();
    expect(proximaDose([])).toBeNull();
  });
});
