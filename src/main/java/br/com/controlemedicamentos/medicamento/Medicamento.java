package br.com.controlemedicamentos.medicamento;

import br.com.controlemedicamentos.compartilhado.EntidadeAuditavel;
import br.com.controlemedicamentos.paciente.Paciente;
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

import java.util.Objects;
import java.util.UUID;

/** Um medicamento de um paciente específico ("a Losartana da Dona Maria"). */
@Entity
@Table(name = "medicamento")
public class Medicamento extends EntidadeAuditavel {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paciente_id", nullable = false)
    private Paciente paciente;

    @Column(nullable = false, length = 150)
    private String nome;

    @Column(name = "principio_ativo", length = 150)
    private String principioAtivo;

    @Column(length = 50)
    private String concentracao;

    @Column(name = "forma_farmaceutica", length = 30)
    private String formaFarmaceutica;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UnidadeMedida unidade;

    /** Transcrição da receita ("tomar em jejum"). Não é orientação do app. */
    @Column(length = 500)
    private String instrucoes;

    @Column(name = "codigo_anvisa", length = 30)
    private String codigoAnvisa;

    @Column(nullable = false)
    private boolean ativo = true;

    protected Medicamento() {
        // JPA
    }

    public Medicamento(Paciente paciente, String nome, UnidadeMedida unidade) {
        this.paciente = Objects.requireNonNull(paciente);
        this.nome = Objects.requireNonNull(nome);
        this.unidade = Objects.requireNonNull(unidade);
    }

    public void alterarDetalhes(String principioAtivo, String concentracao, String formaFarmaceutica,
                                String instrucoes, String codigoAnvisa) {
        this.principioAtivo = principioAtivo;
        this.concentracao = concentracao;
        this.formaFarmaceutica = formaFarmaceutica;
        this.instrucoes = instrucoes;
        this.codigoAnvisa = codigoAnvisa;
    }

    /** Corrige os dados. Trocar a unidade não converte o estoque (a tela avisa). */
    public void editar(String nome, UnidadeMedida unidade, String principioAtivo, String concentracao,
                       String formaFarmaceutica, String instrucoes) {
        this.nome = Objects.requireNonNull(nome);
        this.unidade = Objects.requireNonNull(unidade);
        this.principioAtivo = principioAtivo;
        this.concentracao = concentracao;
        this.formaFarmaceutica = formaFarmaceutica;
        this.instrucoes = instrucoes;
    }

    public void desativar() {
        this.ativo = false;
    }

    /** Voltou a tomar. As receitas antigas continuam encerradas: cadastra-se a receita de novo. */
    public void reativar() {
        this.ativo = true;
    }

    public UUID getId() { return id; }
    public Paciente getPaciente() { return paciente; }
    public String getNome() { return nome; }
    public String getPrincipioAtivo() { return principioAtivo; }
    public String getConcentracao() { return concentracao; }
    public String getFormaFarmaceutica() { return formaFarmaceutica; }
    public UnidadeMedida getUnidade() { return unidade; }
    public String getInstrucoes() { return instrucoes; }
    public String getCodigoAnvisa() { return codigoAnvisa; }
    public boolean isAtivo() { return ativo; }
}
