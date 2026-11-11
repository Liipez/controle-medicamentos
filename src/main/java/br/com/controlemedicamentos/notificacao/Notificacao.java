package br.com.controlemedicamentos.notificacao;

import br.com.controlemedicamentos.dose.Dose;
import br.com.controlemedicamentos.medicamento.Medicamento;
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

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Outbox de notificações. A chave de idempotência é única no banco: o job insere
 * (ON CONFLICT DO NOTHING, ver {@link NotificacaoRepository#inserirSeNaoExistir})
 * e só envia o que conseguiu inserir.
 */
@Entity
@Table(name = "notificacao")
public class Notificacao {

    private static final int TAMANHO_MAX_ERRO = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "chave_idempotencia", nullable = false, unique = true, length = 200)
    private String chaveIdempotencia;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoNotificacao tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private CanalNotificacao canal;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "destinatario_id", nullable = false)
    private Usuario destinatario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "dose_id")
    private Dose dose;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "medicamento_id")
    private Medicamento medicamento;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatusNotificacao status = StatusNotificacao.PENDENTE;

    @Column(nullable = false)
    private short tentativas;

    @Column(name = "ultimo_erro", length = TAMANHO_MAX_ERRO)
    private String ultimoErro;

    @CreationTimestamp
    @Column(name = "criada_em", nullable = false, updatable = false)
    private Instant criadaEm;

    @Column(name = "enviada_em")
    private Instant enviadaEm;

    protected Notificacao() {
        // JPA
    }

    // ---- chaves de idempotência -------------------------------------------

    public static String chaveDose(TipoNotificacao tipo, UUID doseId, UUID destinatarioId, CanalNotificacao canal) {
        return tipo + ":" + doseId + ":" + destinatarioId + ":" + canal;
    }

    /** Um aviso de estoque baixo por dia, por destinatário e canal. */
    public static String chaveEstoqueBaixo(UUID medicamentoId, UUID destinatarioId, CanalNotificacao canal, LocalDate dia) {
        return TipoNotificacao.ESTOQUE_BAIXO + ":" + medicamentoId + ":" + destinatarioId + ":" + canal + ":" + dia;
    }

    // ---- ciclo de vida ------------------------------------------------------

    public void marcarEnviada(Instant agora) {
        this.status = StatusNotificacao.ENVIADA;
        this.enviadaEm = agora;
        this.tentativas++;
        this.ultimoErro = null;
    }

    public void registrarFalha(String erro) {
        this.status = StatusNotificacao.FALHOU;
        this.tentativas++;
        this.ultimoErro = erro == null ? null : erro.substring(0, Math.min(erro.length(), TAMANHO_MAX_ERRO));
    }

    public UUID getId() { return id; }
    public String getChaveIdempotencia() { return chaveIdempotencia; }
    public TipoNotificacao getTipo() { return tipo; }
    public CanalNotificacao getCanal() { return canal; }
    public Usuario getDestinatario() { return destinatario; }
    public Dose getDose() { return dose; }
    public Medicamento getMedicamento() { return medicamento; }
    public StatusNotificacao getStatus() { return status; }
    public int getTentativas() { return tentativas; }
    public String getUltimoErro() { return ultimoErro; }
    public Instant getCriadaEm() { return criadaEm; }
    public Instant getEnviadaEm() { return enviadaEm; }
}
