package br.com.controlemedicamentos.historico;

import br.com.controlemedicamentos.medicamento.UnidadeMedida;
import br.com.controlemedicamentos.paciente.Paciente;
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

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Uma linha do histórico do paciente. Nunca muda depois de gravada. */
@Entity
@Table(name = "evento_paciente")
public class EventoPaciente {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paciente_id", nullable = false, updatable = false)
    private Paciente paciente;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, updatable = false)
    private TipoEvento tipo;

    @Column(nullable = false, updatable = false)
    private Instant quando;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "autor_id", updatable = false)
    private Usuario autor;

    @Column(length = 210, updatable = false)
    private String medicamento;

    @Column(precision = 10, scale = 2, updatable = false)
    private BigDecimal quantidade;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, updatable = false)
    private UnidadeMedida unidade;

    @Column(updatable = false)
    private Instant hora;

    @Column(length = 300, updatable = false)
    private String texto;

    protected EventoPaciente() {
        // JPA
    }

    EventoPaciente(Paciente paciente, TipoEvento tipo, Usuario autor, DetalheEvento d, Instant quando) {
        this.paciente = Objects.requireNonNull(paciente);
        this.tipo = Objects.requireNonNull(tipo);
        this.quando = Objects.requireNonNull(quando);
        this.autor = autor;
        this.medicamento = d.medicamento();
        this.quantidade = d.quantidade();
        this.unidade = d.unidade();
        this.hora = d.hora();
        this.texto = d.texto() == null || d.texto().length() <= 300 ? d.texto() : d.texto().substring(0, 300);
    }

    public UUID getId() { return id; }
    public TipoEvento getTipo() { return tipo; }
    public Instant getQuando() { return quando; }
    public Usuario getAutor() { return autor; }

    public DetalheEvento detalhe() {
        return new DetalheEvento(medicamento, quantidade, unidade, hora, texto);
    }
}
