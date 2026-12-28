package br.com.controlemedicamentos.push;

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

/** Um aparelho que aceitou receber avisos: o endereço do serviço de push e as chaves para cifrar. */
@Entity
@Table(name = "inscricao_push")
public class InscricaoPush {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(nullable = false, length = 1000)
    private String endpoint;

    @Column(nullable = false, length = 200)
    private String p256dh;

    @Column(nullable = false, length = 100)
    private String auth;

    @Column(name = "criada_em", nullable = false, updatable = false)
    private Instant criadaEm;

    protected InscricaoPush() {
        // JPA
    }

    public InscricaoPush(Usuario usuario, String endpoint, String p256dh, String auth, Instant agora) {
        this.usuario = Objects.requireNonNull(usuario);
        this.endpoint = Objects.requireNonNull(endpoint);
        this.criadaEm = Objects.requireNonNull(agora);
        trocarChaves(p256dh, auth);
    }

    /** O mesmo aparelho se inscreveu de novo (talvez com outra conta). */
    public void renovar(Usuario usuario, String p256dh, String auth) {
        this.usuario = Objects.requireNonNull(usuario);
        trocarChaves(p256dh, auth);
    }

    private void trocarChaves(String p256dh, String auth) {
        this.p256dh = Objects.requireNonNull(p256dh);
        this.auth = Objects.requireNonNull(auth);
    }

    public UUID getId() { return id; }
    public Usuario getUsuario() { return usuario; }
    public String getEndpoint() { return endpoint; }
    public String getP256dh() { return p256dh; }
    public String getAuth() { return auth; }
    public Instant getCriadaEm() { return criadaEm; }
}
