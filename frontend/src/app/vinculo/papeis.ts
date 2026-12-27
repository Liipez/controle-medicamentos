import { PapelVinculo } from '../core/api';

/** Como cada papel aparece na tela. */
export const PAPEIS: Record<PapelVinculo, string> = {
  RESPONSAVEL: 'Responsável',
  CUIDADOR: 'Cuidador(a)',
  FAMILIAR: 'Familiar',
  PROPRIO_PACIENTE: 'O próprio paciente',
};
