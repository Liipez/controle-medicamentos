package br.com.controlemedicamentos.paciente;

import br.com.controlemedicamentos.compartilhado.RegraNegocioException;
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
import java.util.Objects;
import java.util.UUID;

/**
 * Liga um usuário a um paciente, com permissões explícitas.
 * É a base da autorização: só se acessa um paciente com vínculo ATIVO.
 */
@Entity
@Table(name = "vinculo_cuidado")
public class VinculoCuidado {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Nulo enquanto o convidado ainda não tem conta (aí vale o emailConvidado). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Column(name = "email_convidado", length = 254)
    private String emailConvidado;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paciente_id", nullable = false)
    private Paciente paciente;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PapelVinculo papel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusVinculo status = StatusVinculo.PENDENTE;

    @Column(name = "pode_editar", nullable = false)
    private boolean podeEditar;

    @Column(name = "pode_registrar_dose", nullable = false)
    private boolean podeRegistrarDose = true;

    @Column(name = "recebe_alertas", nullable = false)
    private boolean recebeAlertas = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "convidado_por")
    private Usuario convidadoPor;

    @CreationTimestamp
    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "aceito_em")
    private Instant aceitoEm;

    @Column(name = "revogado_em")
    private Instant revogadoEm;

    protected VinculoCuidado() {
        // JPA
    }

    private VinculoCuidado(Usuario usuario, Paciente paciente, PapelVinculo papel) {
        this.usuario = usuario;
        this.paciente = Objects.requireNonNull(paciente);
        this.papel = Objects.requireNonNull(papel);
    }

    /** Quem cadastra o paciente vira o responsável, já ativo e com todas as permissões. */
    public static VinculoCuidado responsavel(Usuario usuario, Paciente paciente, Instant agora) {
        VinculoCuidado v = new VinculoCuidado(usuario, paciente, PapelVinculo.RESPONSAVEL);
        v.podeEditar = true;
        v.status = StatusVinculo.ATIVO;
        v.aceitoEm = agora;
        return v;
    }

    /** Convite para outro cuidador/familiar; fica PENDENTE até ser aceito. */
    public static VinculoCuidado convite(Usuario convidado, Paciente paciente, PapelVinculo papel,
                                         Usuario convidadoPor, boolean podeEditar) {
        if (papel == PapelVinculo.RESPONSAVEL) {
            throw new RegraNegocioException("O responsável não é convidado: ele é definido ao cadastrar o paciente");
        }
        VinculoCuidado v = new VinculoCuidado(convidado, paciente, papel);
        v.convidadoPor = convidadoPor;
        v.podeEditar = podeEditar;
        return v;
    }

    /** Convite para quem ainda não tem conta: fica guardado pelo e-mail até a pessoa se cadastrar. */
    public static VinculoCuidado conviteParaEmail(String email, Paciente paciente, PapelVinculo papel,
                                                  Usuario convidadoPor, boolean podeEditar) {
        VinculoCuidado v = convite(null, paciente, papel, convidadoPor, podeEditar);
        v.emailConvidado = Usuario.normalizarEmail(email);
        return v;
    }

    /** A pessoa convidada criou a conta: o convite passa a ser dela. */
    public void ligarConta(Usuario conta) {
        this.usuario = Objects.requireNonNull(conta);
        this.emailConvidado = null;
    }

    public boolean isSemConta() {
        return usuario == null;
    }

    /** O vínculo é desta pessoa (falso para convite sem conta). */
    public boolean eDe(UUID usuarioId) {
        return usuario != null && usuario.getId().equals(usuarioId);
    }

    public void aceitar(Instant agora) {
        if (status != StatusVinculo.PENDENTE) {
            throw new RegraNegocioException("Só é possível aceitar um convite pendente");
        }
        this.status = StatusVinculo.ATIVO;
        this.aceitoEm = agora;
    }

    public void revogar(Instant agora) {
        if (status == StatusVinculo.REVOGADO) {
            return;
        }
        this.status = StatusVinculo.REVOGADO;
        this.revogadoEm = agora;
    }

    public void alterarPermissoes(boolean podeEditar, boolean podeRegistrarDose, boolean recebeAlertas) {
        if (papel == PapelVinculo.RESPONSAVEL && !podeEditar) {
            throw new RegraNegocioException("O responsável sempre pode editar");
        }
        this.podeEditar = podeEditar;
        this.podeRegistrarDose = podeRegistrarDose;
        this.recebeAlertas = recebeAlertas;
    }

    public boolean isAtivo() {
        return status == StatusVinculo.ATIVO;
    }

    public UUID getId() { return id; }
    public Usuario getUsuario() { return usuario; }
    public String getEmailConvidado() { return emailConvidado; }
    public Paciente getPaciente() { return paciente; }
    public PapelVinculo getPapel() { return papel; }
    public StatusVinculo getStatus() { return status; }
    public boolean isPodeEditar() { return podeEditar; }
    public boolean isPodeRegistrarDose() { return podeRegistrarDose; }
    public boolean isRecebeAlertas() { return recebeAlertas; }
    public Usuario getConvidadoPor() { return convidadoPor; }
    public Instant getCriadoEm() { return criadoEm; }
    public Instant getAceitoEm() { return aceitoEm; }
    public Instant getRevogadoEm() { return revogadoEm; }
}
