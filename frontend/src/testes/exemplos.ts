/** Dados de exemplo para os testes. Os campos passados trocam os do exemplo. */

export function remedio(campos: object = {}) {
  return {
    id: 'm1', pacienteId: 'p1', nome: 'Losartana', unidade: 'COMPRIMIDO', principioAtivo: null,
    concentracao: '50mg', formaFarmaceutica: null, instrucoes: null, ativo: true,
    estoque: 30, diasRestantes: null, estoqueBaixo: false, ...campos,
  };
}

export function vinculo(campos: object = {}) {
  return {
    id: 'v1', pacienteId: 'p1', paciente: 'Maria', usuarioId: 'u1', nome: 'Felipe', email: 'felipe@exemplo.com',
    papel: 'RESPONSAVEL', status: 'ATIVO', podeEditar: true, podeRegistrarDose: true, recebeAlertas: true,
    convidadoPor: null, criadoEm: '2026-12-21T12:00:00Z', aceitoEm: null, semConta: false, ...campos,
  };
}
