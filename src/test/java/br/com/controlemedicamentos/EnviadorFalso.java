package br.com.controlemedicamentos;

import br.com.controlemedicamentos.notificacao.CanalNotificacao;
import br.com.controlemedicamentos.notificacao.EnviadorNotificacao;
import br.com.controlemedicamentos.usuario.Usuario;

import java.util.ArrayList;
import java.util.List;

/** "Carteiro falso" dos testes: anota o que seria enviado e pode simular falhas. */
public class EnviadorFalso implements EnviadorNotificacao {

    public record Enviado(String para, String assunto, String texto) {
    }

    private final List<Enviado> enviados = new ArrayList<>();
    private int falhasRestantes;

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
        if (falhasRestantes > 0) {
            falhasRestantes--;
            throw new IllegalStateException("servidor de e-mail fora do ar (simulado)");
        }
        enviados.add(new Enviado(destinatario.getEmail(), assunto, texto));
    }

    public void falharProximas(int vezes) {
        this.falhasRestantes = vezes;
    }

    public List<Enviado> enviados() {
        return List.copyOf(enviados);
    }

    public void limpar() {
        enviados.clear();
        falhasRestantes = 0;
    }
}
