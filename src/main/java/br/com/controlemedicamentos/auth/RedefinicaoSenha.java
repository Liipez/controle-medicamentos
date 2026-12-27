package br.com.controlemedicamentos.auth;

import br.com.controlemedicamentos.usuario.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Um pedido de "Esqueci minha senha". Guarda só o hash do token do link. */
@Entity
@Table(name = "redefinicao_senha")
public class RedefinicaoSenha {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "token_hash", nullable = false, length = 64)
    private String tokenHash;

    @Column(name = "expira_em", nullable = false)
    private Instant expiraEm;

    @Column(name = "usado_em")
    private Instant usadoEm;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    protected RedefinicaoSenha() {
        // JPA
    }

    public RedefinicaoSenha(Usuario usuario, String tokenHash, Instant agora, Instant expiraEm) {
        this.usuario = Objects.requireNonNull(usuario);
        this.tokenHash = Objects.requireNonNull(tokenHash);
        this.criadoEm = Objects.requireNonNull(agora);
        this.expiraEm = Objects.requireNonNull(expiraEm);
    }

    public boolean valeEm(Instant agora) {
        return usadoEm == null && agora.isBefore(expiraEm);
    }

    public void usar(Instant agora) {
        this.usadoEm = agora;
    }

    public Usuario getUsuario() { return usuario; }
}
