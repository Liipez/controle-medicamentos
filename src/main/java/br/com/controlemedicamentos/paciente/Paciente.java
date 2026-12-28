package br.com.controlemedicamentos.paciente;

import br.com.controlemedicamentos.compartilhado.CampoSensivelConverter;
import br.com.controlemedicamentos.compartilhado.EntidadeAuditavel;
import br.com.controlemedicamentos.compartilhado.Fusos;
import br.com.controlemedicamentos.usuario.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;
import java.util.UUID;

/**
 * A pessoa cuidada. Separada de {@link Usuario} porque o idoso pode não ter login;
 * quando tiver, {@code usuario} aponta para a conta dele.
 */
@Entity
@Table(name = "paciente")
public class Paciente extends EntidadeAuditavel {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", unique = true)
    private Usuario usuario;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(name = "data_nascimento")
    private LocalDate dataNascimento;

    @Column(name = "fuso_horario", nullable = false, length = 50)
    private ZoneId fusoHorario = Fusos.PADRAO;

    /** Dado de saúde: cifrado com AES-GCM antes de ir para o banco. */
    @Convert(converter = CampoSensivelConverter.class)
    @Column(name = "observacoes_cifradas")
    private String observacoes;

    protected Paciente() {
        // JPA
    }

    public Paciente(String nome, LocalDate dataNascimento) {
        this.nome = Objects.requireNonNull(nome);
        this.dataNascimento = dataNascimento;
    }

    /** Liga o paciente à conta dele: ele mesmo passa a usar o app. */
    public void ligarConta(Usuario usuario) {
        this.usuario = Objects.requireNonNull(usuario);
    }

    /** O próprio paciente deixou de usar o app (saiu ou foi tirado). */
    public void desligarConta() {
        this.usuario = null;
    }

    /** Se o paciente é a conta deste usuário (sem carregar a conta). */
    public boolean eDaConta(UUID usuarioId) {
        return usuario != null && usuario.getId().equals(usuarioId);
    }

    public void alterarDados(String nome, LocalDate dataNascimento, String observacoes) {
        this.nome = Objects.requireNonNull(nome);
        this.dataNascimento = dataNascimento;
        this.observacoes = observacoes;
    }

    public void alterarObservacoes(String observacoes) {
        this.observacoes = observacoes;
    }

    public void alterarFusoHorario(ZoneId fuso) {
        this.fusoHorario = Objects.requireNonNull(fuso);
    }

    public UUID getId() { return id; }
    public Usuario getUsuario() { return usuario; }
    public String getNome() { return nome; }
    public LocalDate getDataNascimento() { return dataNascimento; }
    public ZoneId getFusoHorario() { return fusoHorario; }
    public String getObservacoes() { return observacoes; }
}
