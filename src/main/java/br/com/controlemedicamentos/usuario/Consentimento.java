package br.com.controlemedicamentos.usuario;

import br.com.controlemedicamentos.compartilhado.RegraNegocioException;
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

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Prova de consentimento (LGPD): qual termo, qual versão, quando aceito e quando revogado. */
@Entity
@Table(name = "consentimento")
public class Consentimento {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private TipoConsentimento tipo;

    @Column(name = "versao_termo", nullable = false, length = 20)
    private String versaoTermo;

    @Column(name = "aceito_em", nullable = false)
    private Instant aceitoEm;

    @Column(name = "revogado_em")
    private Instant revogadoEm;

    protected Consentimento() {
        // JPA
    }

    public Consentimento(Usuario usuario, TipoConsentimento tipo, String versaoTermo, Instant aceitoEm) {
        this.usuario = Objects.requireNonNull(usuario);
        this.tipo = Objects.requireNonNull(tipo);
        this.versaoTermo = Objects.requireNonNull(versaoTermo);
        this.aceitoEm = Objects.requireNonNull(aceitoEm);
    }

    public void revogar(Instant agora) {
        if (revogadoEm != null) {
            throw new RegraNegocioException("Consentimento já revogado");
        }
        this.revogadoEm = agora;
    }

    public boolean isVigente() {
        return revogadoEm == null;
    }

    public UUID getId() { return id; }
    public Usuario getUsuario() { return usuario; }
    public TipoConsentimento getTipo() { return tipo; }
    public String getVersaoTermo() { return versaoTermo; }
    public Instant getAceitoEm() { return aceitoEm; }
    public Instant getRevogadoEm() { return revogadoEm; }
}
