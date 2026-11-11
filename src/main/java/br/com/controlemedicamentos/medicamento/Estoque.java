package br.com.controlemedicamentos.medicamento;

import br.com.controlemedicamentos.compartilhado.RegraNegocioException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Saldo do medicamento (1:1, mesma chave). Toda alteração deve gerar uma
 * {@link MovimentacaoEstoque}; o saldo é mantido aqui só para o aviso ser barato.
 */
@Entity
@Table(name = "estoque")
public class Estoque {

    @Id
    @Column(name = "medicamento_id")
    private UUID medicamentoId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "medicamento_id")
    private Medicamento medicamento;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal quantidade = BigDecimal.ZERO;

    @Column(name = "dias_para_aviso", nullable = false)
    private short diasParaAviso = 5;

    /** Lock otimista: duas baixas simultâneas não se sobrescrevem. */
    @Version
    @Column(nullable = false)
    private long versao;

    @UpdateTimestamp
    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected Estoque() {
        // JPA
    }

    public Estoque(Medicamento medicamento) {
        this.medicamento = Objects.requireNonNull(medicamento);
    }

    /** Soma (positivo) ou subtrai (negativo). O saldo nunca fica negativo. */
    void aplicar(BigDecimal delta) {
        BigDecimal novo = quantidade.add(delta);
        if (novo.signum() < 0) {
            throw new RegraNegocioException("Estoque insuficiente: saldo " + quantidade + ", movimento " + delta);
        }
        this.quantidade = novo;
    }

    public void alterarDiasParaAviso(int dias) {
        if (dias < 1 || dias > 60) {
            throw new RegraNegocioException("Dias para aviso deve estar entre 1 e 60");
        }
        this.diasParaAviso = (short) dias;
    }

    public UUID getMedicamentoId() { return medicamentoId; }
    public Medicamento getMedicamento() { return medicamento; }
    public BigDecimal getQuantidade() { return quantidade; }
    public int getDiasParaAviso() { return diasParaAviso; }
    public long getVersao() { return versao; }
    public Instant getAtualizadoEm() { return atualizadoEm; }
}
