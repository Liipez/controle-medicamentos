package br.com.controlemedicamentos.dose;

import br.com.controlemedicamentos.compartilhado.EntidadeAuditavel;
import br.com.controlemedicamentos.compartilhado.RegraNegocioException;
import br.com.controlemedicamentos.paciente.Paciente;
import br.com.controlemedicamentos.posologia.Posologia;
import br.com.controlemedicamentos.usuario.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Uma dose concreta no calendário.
 *
 * <pre>
 * PENDENTE --usuário--> TOMADA | PULADA
 * PENDENTE --job (após tolerância)--> PERDIDA
 * PERDIDA  --usuário (tomou atrasado)--> TOMADA | PULADA
 * </pre>
 */
@Entity
@Table(name = "dose")
public class Dose extends EntidadeAuditavel {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "posologia_id", nullable = false)
    private Posologia posologia;

    /** Desnormalizado (posologia → medicamento → paciente) para autorização e painel. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paciente_id", nullable = false)
    private Paciente paciente;

    @Column(name = "agendada_para", nullable = false)
    private Instant agendadaPara;

    /** Copiada da posologia na geração: mudar a posologia não reescreve o histórico. */
    @Column(nullable = false, precision = 8, scale = 2)
    private BigDecimal quantidade;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatusDose status = StatusDose.PENDENTE;

    /** Quando marcou no app. */
    @Column(name = "registrada_em")
    private Instant registradaEm;

    /** Quando de fato tomou (pode ser antes de registrar). */
    @Column(name = "tomada_em")
    private Instant tomadaEm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "registrada_por")
    private Usuario registradaPor;

    @Column(length = 255)
    private String observacao;

    /** Usuário marcando "tomei" x job marcando "perdida" ao mesmo tempo: um dos dois falha. */
    @Version
    @Column(nullable = false)
    private long versao;

    protected Dose() {
        // JPA
    }

    public Dose(Posologia posologia, Instant agendadaPara) {
        this.posologia = Objects.requireNonNull(posologia);
        this.paciente = posologia.getMedicamento().getPaciente();
        this.agendadaPara = Objects.requireNonNull(agendadaPara);
        this.quantidade = posologia.getQuantidadePorDose();
    }

    public void marcarTomada(Usuario por, Instant tomadaEm, Instant agora) {
        exigirStatus(StatusDose.PENDENTE, StatusDose.PERDIDA);
        if (tomadaEm.isAfter(agora)) {
            throw new RegraNegocioException("O horário em que tomou não pode estar no futuro");
        }
        this.status = StatusDose.TOMADA;
        this.tomadaEm = tomadaEm;
        registrar(por, agora, null);
    }

    public void marcarPulada(Usuario por, String motivo, Instant agora) {
        exigirStatus(StatusDose.PENDENTE, StatusDose.PERDIDA);
        this.status = StatusDose.PULADA;
        registrar(por, agora, motivo);
    }

    /** Desfaz o Tomei / Pulei marcado sem querer. Passado o prazo, volta como perdida. */
    public void desfazer(Instant agora) {
        exigirStatus(StatusDose.TOMADA, StatusDose.PULADA);
        this.status = expirou(agora) ? StatusDose.PERDIDA : StatusDose.PENDENTE;
        this.tomadaEm = null;
        this.registradaPor = null;
        this.registradaEm = null;
        this.observacao = null;
    }

    /** Chamado pelo job. Retorna false se ainda está dentro da tolerância. */
    public boolean marcarPerdidaSeExpirou(Instant agora) {
        if (status != StatusDose.PENDENTE || !expirou(agora)) {
            return false;
        }
        this.status = StatusDose.PERDIDA;
        return true;
    }

    public boolean expirou(Instant agora) {
        Instant limite = agendadaPara.plus(Duration.ofMinutes(posologia.getToleranciaMinutos()));
        return agora.isAfter(limite);
    }

    private void registrar(Usuario por, Instant agora, String observacao) {
        this.registradaPor = por;
        this.registradaEm = agora;
        this.observacao = observacao;
    }

    private void exigirStatus(StatusDose... permitidos) {
        for (StatusDose s : permitidos) {
            if (status == s) {
                return;
            }
        }
        throw new RegraNegocioException("Dose com status " + status + " não pode ser alterada");
    }

    public UUID getId() { return id; }
    public Posologia getPosologia() { return posologia; }
    public Paciente getPaciente() { return paciente; }
    public Instant getAgendadaPara() { return agendadaPara; }
    public BigDecimal getQuantidade() { return quantidade; }
    public StatusDose getStatus() { return status; }
    public Instant getRegistradaEm() { return registradaEm; }
    public Instant getTomadaEm() { return tomadaEm; }
    public Usuario getRegistradaPor() { return registradaPor; }
    public String getObservacao() { return observacao; }
    public long getVersao() { return versao; }
}
