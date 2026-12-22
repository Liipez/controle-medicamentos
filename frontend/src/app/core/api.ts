/**
 * O formato do que a API manda e recebe.
 * Cada interface aqui é o "espelho" de um record Java do back-end, com os mesmos nomes de campo.
 * Ex.: TokenResponse.java  →  interface TokenResponse
 */

export interface TokenResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
}

export interface Usuario {
  id: string;
  nome: string;
  email: string;
  fusoHorario: string;
}

export type StatusDose = 'PENDENTE' | 'TOMADA' | 'PULADA' | 'PERDIDA';

export interface Dose {
  id: string;
  medicamentoId: string;
  medicamento: string;
  concentracao: string | null;
  instrucoes: string | null;
  quantidade: number;
  unidade: string;
  /** Já no fuso do paciente, ex.: "2026-12-21T18:00:00-03:00". Use horaDe() para mostrar. */
  horario: string;
  status: StatusDose;
  atrasada: boolean;
  tomadaEm: string | null;
  registradaPor: string | null;
  observacao: string | null;
}

export interface Agenda {
  pacienteId: string;
  paciente: string;
  data: string;
  fusoHorario: string;
  resumo: {
    total: number;
    tomadas: number;
    puladas: number;
    perdidas: number;
    pendentes: number;
    atrasadas: number;
  };
  doses: Dose[];
}

export interface RegistroDose {
  dose: Dose;
  estoqueRestante: number | null;
  /** Mensagem para mostrar, ex.: estoque não tinha o suficiente. */
  aviso: string | null;
}

export type PapelVinculo = 'RESPONSAVEL' | 'CUIDADOR' | 'FAMILIAR';
export type StatusVinculo = 'PENDENTE' | 'ATIVO' | 'REVOGADO';

/** Um convite ou vínculo de cuidado (VinculoResponse no back-end). */
export interface Convite {
  id: string;
  pacienteId: string;
  paciente: string;
  usuarioId: string;
  nome: string;
  email: string;
  papel: PapelVinculo;
  status: StatusVinculo;
  podeEditar: boolean;
  podeRegistrarDose: boolean;
  recebeAlertas: boolean;
  convidadoPor: string | null;
  criadoEm: string;
  aceitoEm: string | null;
}

/**
 * "2026-12-21T18:00:00-03:00" → "18:00".
 * Lê a hora direto do texto, de propósito: a API já mandou no fuso do paciente.
 * Converter com new Date() mostraria a hora do fuso do celular, que pode ser outro.
 */
export function horaDe(iso: string): string {
  return iso.substring(iso.indexOf('T') + 1, iso.indexOf('T') + 6);
}

/** Um paciente, como a API devolve (PacienteResponse.java). */
export interface Paciente {
  id: string;
  nome: string;
  dataNascimento: string | null;
  observacoes: string | null;
}

/** O que mandamos para cadastrar (PacienteRequest.java). */
export interface PacienteRequest {
  nome: string;
  dataNascimento: string | null;
  observacoes: string | null;
}
