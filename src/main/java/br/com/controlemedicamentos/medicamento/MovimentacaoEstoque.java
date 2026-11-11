package br.com.controlemedicamentos.medicamento;

import br.com.controlemedicamentos.compartilhado.RegraNegocioException;
import br.com.controlemedicamentos.dose.Dose;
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
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Histórico imutável do estoque. Criar uma movimentação já aplica o delta ao saldo,
 * então saldo e histórico não ficam dessincronizados.
 */
@Entity
@Table(name = "movimentacao_estoque")
public class MovimentacaoEstoque {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "medicamento_id", nullable = false)
    private Estoque estoque;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoMovimentacao tipo;

    /** Positiva = entrada, negativa = saída. */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal quantidade;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "dose_id")
    private Dose dose;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Column(length = 255)
    private String observacao;

    @CreationTimestamp
    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    protected MovimentacaoEstoque() {
        // JPA
    }

    private MovimentacaoEstoque(Estoque estoque, TipoMovimentacao tipo, BigDecimal quantidade,
                                Dose dose, Usuario usuario, String observacao) {
        this.estoque = Objects.requireNonNull(estoque);
        this.tipo = tipo;
        this.quantidade = quantidade;
        this.dose = dose;
        this.usuario = usuario;
        this.observacao = observacao;
        estoque.aplicar(quantidade);
    }

    public static MovimentacaoEstoque entrada(Estoque estoque, BigDecimal quantidade, Usuario usuario, String observacao) {
        exigirPositivo(quantidade);
        return new MovimentacaoEstoque(estoque, TipoMovimentacao.ENTRADA, quantidade, null, usuario, observacao);
    }

    public static MovimentacaoEstoque baixaDose(Estoque estoque, Dose dose, Usuario usuario) {
        return new MovimentacaoEstoque(estoque, TipoMovimentacao.BAIXA_DOSE, dose.getQuantidade().negate(),
                dose, usuario, null);
    }

    public static MovimentacaoEstoque estornoDose(Estoque estoque, Dose dose, Usuario usuario) {
        return new MovimentacaoEstoque(estoque, TipoMovimentacao.ESTORNO_DOSE, dose.getQuantidade(),
                dose, usuario, null);
    }

    public static MovimentacaoEstoque ajuste(Estoque estoque, BigDecimal delta, Usuario usuario, String motivo) {
        if (delta.signum() == 0) {
            throw new RegraNegocioException("Ajuste não pode ser zero");
        }
        return new MovimentacaoEstoque(estoque, TipoMovimentacao.AJUSTE, delta, null, usuario,
                Objects.requireNonNull(motivo, "Informe o motivo do ajuste"));
    }

    private static void exigirPositivo(BigDecimal quantidade) {
        if (quantidade == null || quantidade.signum() <= 0) {
            throw new RegraNegocioException("Quantidade deve ser positiva");
        }
    }

    public UUID getId() { return id; }
    public Estoque getEstoque() { return estoque; }
    public TipoMovimentacao getTipo() { return tipo; }
    public BigDecimal getQuantidade() { return quantidade; }
    public Dose getDose() { return dose; }
    public Usuario getUsuario() { return usuario; }
    public String getObservacao() { return observacao; }
    public Instant getCriadoEm() { return criadoEm; }
}
