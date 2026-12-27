package br.com.controlemedicamentos.usuario;

import br.com.controlemedicamentos.compartilhado.EntidadeAuditavel;
import br.com.controlemedicamentos.compartilhado.Fusos;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.ZoneId;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "usuario")
public class Usuario extends EntidadeAuditavel {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(nullable = false, length = 254)
    private String email;

    @Column(name = "senha_hash", nullable = false, length = 100)
    private String senhaHash;

    @Column(length = 20)
    private String telefone;

    @Column(name = "telegram_chat_id", length = 50)
    private String telegramChatId;

    @Column(name = "fuso_horario", nullable = false, length = 50)
    private ZoneId fusoHorario = Fusos.PADRAO;

    @Column(nullable = false)
    private boolean ativo = true;

    /** Quando a senha mudou pela última vez: tokens emitidos antes disso não valem mais. */
    @Column(name = "senha_alterada_em")
    private Instant senhaAlteradaEm;

    protected Usuario() {
        // JPA
    }

    /** @param senhaHash senha já codificada pelo PasswordEncoder, nunca em texto puro */
    public Usuario(String nome, String email, String senhaHash) {
        this.nome = Objects.requireNonNull(nome);
        this.email = normalizarEmail(email);
        this.senhaHash = Objects.requireNonNull(senhaHash);
    }

    public static String normalizarEmail(String email) {
        return Objects.requireNonNull(email).trim().toLowerCase(Locale.ROOT);
    }

    public void alterarNome(String nome) {
        this.nome = Objects.requireNonNull(nome);
    }

    public void alterarEmail(String email) {
        this.email = normalizarEmail(email);
    }

    /** @param novoHash senha já codificada pelo PasswordEncoder */
    public void alterarSenha(String novoHash, Instant agora) {
        this.senhaHash = Objects.requireNonNull(novoHash);
        this.senhaAlteradaEm = Objects.requireNonNull(agora);
    }

    public void vincularTelegram(String chatId) {
        this.telegramChatId = chatId;
    }

    public void alterarFusoHorario(ZoneId fuso) {
        this.fusoHorario = Objects.requireNonNull(fuso);
    }

    public void desativar() {
        this.ativo = false;
    }

    public UUID getId() { return id; }
    public String getNome() { return nome; }
    public String getEmail() { return email; }
    public String getSenhaHash() { return senhaHash; }
    public String getTelefone() { return telefone; }
    public String getTelegramChatId() { return telegramChatId; }
    public ZoneId getFusoHorario() { return fusoHorario; }
    public boolean isAtivo() { return ativo; }
    public Instant getSenhaAlteradaEm() { return senhaAlteradaEm; }
}
