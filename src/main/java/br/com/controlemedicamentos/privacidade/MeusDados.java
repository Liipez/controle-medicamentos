package br.com.controlemedicamentos.privacidade;

import br.com.controlemedicamentos.posologia.PosologiaResponse;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Cópia de tudo o que o app guarda sobre o usuário (LGPD, art. 18: direito de acesso e
 * portabilidade). Inclui os pacientes de quem ele é o responsável, porque foi ele quem
 * cadastrou esses dados. De pacientes de outros responsáveis, vai só o vínculo.
 */
public record MeusDados(
        Instant geradoEm,
        Conta conta,
        List<ConsentimentoDado> consentimentos,
        List<VinculoDado> vinculos,
        List<PacienteDado> pacientesSobSuaResponsabilidade,
        List<NotificacaoDado> avisosRecebidos) {

    public record Conta(UUID id, String nome, String email, String telefone, String fusoHorario, Instant criadaEm) {
    }

    public record ConsentimentoDado(String tipo, String versaoTermo, Instant aceitoEm, Instant revogadoEm) {
    }

    public record VinculoDado(UUID pacienteId, String paciente, String papel, String status,
                              boolean podeEditar, boolean podeRegistrarDose, boolean recebeAlertas,
                              Instant criadoEm, Instant aceitoEm, Instant revogadoEm) {
    }

    public record PacienteDado(UUID id, String nome, LocalDate dataNascimento, String observacoes,
                               String fusoHorario, List<MedicamentoDado> medicamentos, List<DoseDado> doses) {
    }

    public record MedicamentoDado(UUID id, String nome, String principioAtivo, String concentracao,
                                  String formaFarmaceutica, String unidade, String instrucoes, boolean ativo,
                                  BigDecimal estoqueAtual, List<PosologiaResponse> posologias,
                                  List<MovimentacaoDado> movimentacoesDeEstoque) {
    }

    public record MovimentacaoDado(String tipo, BigDecimal quantidade, String observacao, Instant em) {
    }

    public record DoseDado(String medicamento, Instant agendadaPara, BigDecimal quantidade, String status,
                           Instant tomadaEm, Instant registradaEm, String observacao) {
    }

    public record NotificacaoDado(String tipo, String canal, String status, Instant criadaEm, Instant enviadaEm) {
    }
}
