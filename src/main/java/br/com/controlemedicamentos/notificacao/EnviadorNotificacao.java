package br.com.controlemedicamentos.notificacao;

import br.com.controlemedicamentos.usuario.Usuario;

/**
 * Um canal de envio (e-mail, Telegram, push...). Para adicionar um canal novo,
 * basta criar outro bean que implemente esta interface: o resto do sistema já o usa.
 */
public interface EnviadorNotificacao {

    CanalNotificacao canal();

    /** Se este usuário pode receber por este canal (ex.: Telegram exige o chat vinculado). */
    boolean alcanca(Usuario destinatario);

    /** Lança exceção se falhar: o despacho registra a falha e tenta de novo depois. */
    void enviar(Usuario destinatario, String assunto, String texto);
}
