import { Dose } from '../core/api';

/** A dose que a pessoa deve tomar agora: a primeira a tomar, atrasadas antes, depois pelo horário. */
export function proximaDose(doses: Dose[]): Dose | null {
  return (
    doses
      .filter((d) => d.status === 'PENDENTE')
      .sort((a, b) => Number(b.atrasada) - Number(a.atrasada) || a.horario.localeCompare(b.horario))[0] ?? null
  );
}
