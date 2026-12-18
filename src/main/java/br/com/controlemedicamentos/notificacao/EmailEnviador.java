package br.com.controlemedicamentos.notificacao;

import br.com.controlemedicamentos.usuario.Usuario;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** Envia por e-mail (SMTP). Só existe se app.notificacoes.email.habilitado=true. */
@Component
@ConditionalOnProperty(name = "app.notificacoes.email.habilitado", havingValue = "true")
public class EmailEnviador implements EnviadorNotificacao {

    private final JavaMailSender mail;
    private final String remetente;

    public EmailEnviador(JavaMailSender mail, @Value("${app.notificacoes.email.remetente}") String remetente) {
        this.mail = mail;
        this.remetente = remetente;
    }

    @Override
    public CanalNotificacao canal() {
        return CanalNotificacao.EMAIL;
    }

    @Override
    public boolean alcanca(Usuario destinatario) {
        return destinatario.isAtivo();
    }

    @Override
    public void enviar(Usuario destinatario, String assunto, String texto) {
        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setFrom(remetente);
        msg.setTo(destinatario.getEmail());
        msg.setSubject(assunto);
        msg.setText("Olá, " + destinatario.getNome() + "!\n\n" + texto + RODAPE);
        mail.send(msg);
    }

    private static final String RODAPE = """


            --
            Controle de Medicamentos
            Este aviso apenas organiza o que foi prescrito pelo médico e não é orientação médica.
            """;
}
