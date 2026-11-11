package br.com.controlemedicamentos.posologia;

import br.com.controlemedicamentos.compartilhado.EntidadeAuditavel;
import br.com.controlemedicamentos.compartilhado.Fusos;
import br.com.controlemedicamentos.compartilhado.RegraNegocioException;
import br.com.controlemedicamentos.medicamento.Medicamento;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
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
import org.hibernate.annotations.SortNatural;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Objects;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.UUID;

/**
 * A REGRA de horários. Guarda horário local + fuso (nunca um instante UTC):
 * "8h" continua sendo 8h no relógio do paciente. As {@code Dose}s concretas são
 * geradas a partir daqui numa janela deslizante, marcada por {@code dosesGeradasAte}.
 */
@Entity
@Table(name = "posologia")
public class Posologia extends EntidadeAuditavel {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "medicamento_id", nullable = false)
    private Medicamento medicamento;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoPosologia tipo;

    @Column(name = "quantidade_por_dose", nullable = false, precision = 8, scale = 2)
    private BigDecimal quantidadePorDose;

    /** Só INTERVALO. */
    @Column(name = "intervalo_horas")
    private Short intervaloHoras;

    /** Só INTERVALO: horário local da primeira dose de cada ciclo. */
    @Column(name = "horario_inicio")
    private LocalTime horarioInicio;

    /** Só HORARIOS_FIXOS. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "posologia_horario", joinColumns = @JoinColumn(name = "posologia_id"))
    @Column(name = "horario", nullable = false)
    @SortNatural
    private SortedSet<LocalTime> horarios = new TreeSet<>();

    @Column(name = "data_inicio", nullable = false)
    private LocalDate dataInicio;

    /** null = uso contínuo. */
    @Column(name = "data_fim")
    private LocalDate dataFim;

    @Column(name = "fuso_horario", nullable = false, length = 50)
    private ZoneId fusoHorario = Fusos.PADRAO;

    /** Depois desse tempo sem confirmação, a dose vira PERDIDA e o familiar é avisado. */
    @Column(name = "tolerancia_minutos", nullable = false)
    private short toleranciaMinutos = 30;

    @Column(nullable = false)
    private boolean ativa = true;

    /** Watermark da janela deslizante: doses já existem até este instante. */
    @Column(name = "doses_geradas_ate")
    private Instant dosesGeradasAte;

    protected Posologia() {
        // JPA
    }

    private Posologia(Medicamento medicamento, TipoPosologia tipo, BigDecimal quantidadePorDose,
                      LocalDate dataInicio, LocalDate dataFim, ZoneId fusoHorario) {
        this.medicamento = Objects.requireNonNull(medicamento);
        this.tipo = tipo;
        if (quantidadePorDose == null || quantidadePorDose.signum() <= 0) {
            throw new RegraNegocioException("Quantidade por dose deve ser positiva");
        }
        this.quantidadePorDose = quantidadePorDose;
        this.dataInicio = Objects.requireNonNull(dataInicio);
        if (dataFim != null && dataFim.isBefore(dataInicio)) {
            throw new RegraNegocioException("Data de fim anterior à data de início");
        }
        this.dataFim = dataFim;
        this.fusoHorario = fusoHorario != null ? fusoHorario : Fusos.PADRAO;
    }

    /** Ex.: "1 comprimido a cada 8 horas, começando às 06:00, por 7 dias". */
    public static Posologia aCadaHoras(Medicamento medicamento, BigDecimal quantidadePorDose, int intervaloHoras,
                                       LocalTime horarioInicio, LocalDate dataInicio, LocalDate dataFim,
                                       ZoneId fusoHorario) {
        if (intervaloHoras < 1 || intervaloHoras > 168) {
            throw new RegraNegocioException("Intervalo deve estar entre 1 e 168 horas");
        }
        Posologia p = new Posologia(medicamento, TipoPosologia.INTERVALO, quantidadePorDose,
                dataInicio, dataFim, fusoHorario);
        p.intervaloHoras = (short) intervaloHoras;
        p.horarioInicio = Objects.requireNonNull(horarioInicio);
        return p;
    }

    /** Ex.: "1 comprimido às 08:00 e às 20:00, uso contínuo". */
    public static Posologia horariosFixos(Medicamento medicamento, BigDecimal quantidadePorDose,
                                          java.util.Collection<LocalTime> horarios, LocalDate dataInicio,
                                          LocalDate dataFim, ZoneId fusoHorario) {
        if (horarios == null || horarios.isEmpty()) {
            throw new RegraNegocioException("Informe ao menos um horário");
        }
        Posologia p = new Posologia(medicamento, TipoPosologia.HORARIOS_FIXOS, quantidadePorDose,
                dataInicio, dataFim, fusoHorario);
        p.horarios.addAll(horarios);
        return p;
    }

    public void alterarTolerancia(int minutos) {
        if (minutos < 5 || minutos > 720) {
            throw new RegraNegocioException("Tolerância deve estar entre 5 e 720 minutos");
        }
        this.toleranciaMinutos = (short) minutos;
    }

    public void registrarDosesGeradasAte(Instant ate) {
        if (dosesGeradasAte == null || ate.isAfter(dosesGeradasAte)) {
            this.dosesGeradasAte = ate;
        }
    }

    public void encerrar() {
        this.ativa = false;
    }

    public UUID getId() { return id; }
    public Medicamento getMedicamento() { return medicamento; }
    public TipoPosologia getTipo() { return tipo; }
    public BigDecimal getQuantidadePorDose() { return quantidadePorDose; }
    public Integer getIntervaloHoras() { return intervaloHoras == null ? null : intervaloHoras.intValue(); }
    public LocalTime getHorarioInicio() { return horarioInicio; }
    public SortedSet<LocalTime> getHorarios() { return Collections.unmodifiableSortedSet(horarios); }
    public LocalDate getDataInicio() { return dataInicio; }
    public LocalDate getDataFim() { return dataFim; }
    public ZoneId getFusoHorario() { return fusoHorario; }
    public int getToleranciaMinutos() { return toleranciaMinutos; }
    public boolean isAtiva() { return ativa; }
    public Instant getDosesGeradasAte() { return dosesGeradasAte; }
}
