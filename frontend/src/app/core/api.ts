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

export type PapelVinculo = 'RESPONSAVEL' | 'CUIDADOR' | 'FAMILIAR' | 'PROPRIO_PACIENTE';
export type StatusVinculo = 'PENDENTE' | 'ATIVO' | 'REVOGADO';

/** Um convite ou vínculo de cuidado (VinculoResponse no back-end). */
export interface Convite {
  id: string;
  pacienteId: string;
  paciente: string;
  /** null enquanto o convidado ainda não tem conta (semConta). */
  usuarioId: string | null;
  nome: string | null;
  email: string;
  papel: PapelVinculo;
  status: StatusVinculo;
  podeEditar: boolean;
  podeRegistrarDose: boolean;
  recebeAlertas: boolean;
  convidadoPor: string | null;
  criadoEm: string;
  aceitoEm: string | null;
  /** Convite guardado pelo e-mail: a pessoa ainda não criou a conta. */
  semConta: boolean;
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
  /** O meu papel com este paciente: decide o que a tela mostra. */
  meuPapel: PapelVinculo;
  podeEditar: boolean;
  podeRegistrarDose: boolean;
  /** O paciente sou eu (é a minha conta). */
  souEu: boolean;
  /** O próprio paciente tem conta no app (ou eu, ou alguém convidado). */
  temAcessoProprio: boolean;
}

/** O que mandamos para cadastrar (PacienteRequest.java). */
export interface PacienteRequest {
  nome: string;
  dataNascimento: string | null;
  observacoes: string | null;
  /** Só ao cadastrar: os remédios são de quem está cadastrando. */
  paraMim?: boolean;
}

/** As unidades que o back-end aceita (UnidadeMedida.java). */
export type UnidadeMedida = 'COMPRIMIDO' | 'CAPSULA' | 'ML' | 'GOTA' | 'APLICACAO' | 'SACHE' | 'UNIDADE';

/** Um remédio do paciente, com o estoque (MedicamentoResponse.java). */
export interface Medicamento {
  id: string;
  pacienteId: string;
  nome: string;
  unidade: UnidadeMedida;
  principioAtivo: string | null;
  concentracao: string | null;
  formaFarmaceutica: string | null;
  instrucoes: string | null;
  ativo: boolean;
  estoque: number;
  /** Quantos dias ainda dá. null quando ainda não tem receita. */
  diasRestantes: number | null;
  estoqueBaixo: boolean;
}

/** O que mandamos para cadastrar um remédio (MedicamentoRequest.java). */
export interface MedicamentoRequest {
  nome: string;
  unidade: UnidadeMedida;
  concentracao: string | null;
  instrucoes: string | null;
  estoqueInicial: number | null;
}

/** O que mandamos para corrigir um remédio (MedicamentoEdicaoRequest.java). */
export interface MedicamentoEdicao {
  nome: string;
  unidade: UnidadeMedida;
  principioAtivo: string | null;
  concentracao: string | null;
  formaFarmaceutica: string | null;
  instrucoes: string | null;
}

export type TipoMovimentacao = 'ENTRADA' | 'BAIXA_DOSE' | 'ESTORNO_DOSE' | 'AJUSTE';

/** Saldo e histórico do estoque (EstoqueResponse.java). */
export interface Estoque {
  medicamentoId: string;
  medicamento: string;
  unidade: UnidadeMedida;
  quantidade: number;
  diasParaAviso: number;
  diasRestantes: number | null;
  estoqueBaixo: boolean;
  /** Da mais nova para a mais antiga. */
  historico: {
    tipo: TipoMovimentacao;
    quantidade: number;
    observacao: string | null;
    registradaPor: string | null;
    /** Instante em UTC, ex.: "2026-12-21T21:00:00Z". */
    em: string;
  }[];
}

export type TipoPosologia = 'HORARIOS_FIXOS' | 'INTERVALO';

/** Uma receita: os horários de um remédio (PosologiaResponse.java). */
export interface Posologia {
  id: string;
  medicamentoId: string;
  tipo: TipoPosologia;
  quantidadePorDose: number;
  intervaloHoras: number | null;
  /** "06:00" ou "06:00:00" */
  horarioInicio: string | null;
  horarios: string[];
  dataInicio: string;
  dataFim: string | null;
  fusoHorario: string;
  toleranciaMinutos: number;
  ativa: boolean;
  /** Já no fuso do paciente. Use horaDe() para mostrar. */
  proximasDoses: string[];
}

/** O que mandamos para cadastrar uma receita (PosologiaRequest.java). */
export interface PosologiaRequest {
  tipo: TipoPosologia;
  quantidadePorDose: number;
  intervaloHoras: number | null;
  horarioInicio: string | null;
  horarios: string[] | null;
  dataInicio: string | null;
  dataFim: string | null;
  toleranciaMinutos: number | null;
}

/** Contagens de doses; adesao em % (0 a 100), null quando nenhuma dose venceu ainda. */
export interface Numeros {
  total: number;
  tomadas: number;
  puladas: number;
  perdidas: number;
  pendentes: number;
  adesao: number | null;
}

/** O painel de adesão (PainelResponse.java). */
export interface Painel {
  pacienteId: string;
  paciente: string;
  de: string;
  ate: string;
  geral: Numeros;
  porDia: { data: string; numeros: Numeros }[];
  porMedicamento: { medicamento: string; numeros: Numeros }[];
  estoqueBaixo: {
    medicamentoId: string;
    nome: string;
    quantidade: number;
    unidade: UnidadeMedida;
    diasRestantes: number | null;
  }[];
}

/** Uma linha do histórico (HistoricoService.EventoResponse). `quando` vem no fuso do paciente. */
export interface EventoHistorico {
  id: string;
  quando: string;
  dia: string;
  frase: string;
}

/** Uma página do histórico, do mais novo para o mais antigo. */
export interface Historico {
  eventos: EventoHistorico[];
  temMais: boolean;
}

/** Um mês do calendário (CalendarioResponse.java); mês como "2026-12". */
export interface Calendario {
  mes: string;
  primeiroMes: string;
  mesAtual: string;
  dias: { data: string; numeros: Numeros }[];
}

/** Um remédio da lista de compras (ComprasResponse.Item). */
export interface ItemCompra {
  medicamentoId: string;
  nome: string;
  unidade: UnidadeMedida;
  estoque: number;
  diasRestantes: number;
  /** Quanto falta para 30 dias de uso, já arredondado para cima. */
  comprar: number;
  podeEditar: boolean;
}

/** O que comprar para um paciente (ComprasResponse.java). */
export interface ComprasPaciente {
  pacienteId: string;
  paciente: string;
  itens: ItemCompra[];
}

/** O que cada pessoa pode fazer com o paciente (PermissoesRequest.java). */
export interface Permissoes {
  podeEditar: boolean;
  podeRegistrarDose: boolean;
  recebeAlertas: boolean;
}

/** Convite para alguém que já tem conta (ConviteRequest.java). */
export interface ConviteRequest extends Permissoes {
  email: string;
  papel: PapelVinculo;
}

/** "08:00:00" ou "08:00" → "08:00" */
export function horaCurta(hora: string): string {
  return hora.substring(0, 5);
}

const DIAS_DA_SEMANA = ['dom.', 'seg.', 'ter.', 'qua.', 'qui.', 'sex.', 'sáb.'];

/** "2026-12-25" → "sex., 25/12" */
export function diaCurto(data: string): string {
  const [a, m, d] = data.split('-').map(Number);
  return `${DIAS_DA_SEMANA[new Date(a, m - 1, d).getDay()]}, ${data.substring(8, 10)}/${data.substring(5, 7)}`;
}

/** Hoje no relógio do celular, como "2026-12-21". */
export function hojeNoCelular(): string {
  const d = new Date();
  const p = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
}

/** "1945-03-10" → "10/03/1945" */
export function dataBr(data: string): string {
  return data.split('-').reverse().join('/');
}
