package br.com.controlemedicamentos.auth;

/** Mesma mensagem para e-mail inexistente e senha errada: não revela quem tem conta. */
public class CredenciaisInvalidasException extends RuntimeException {

    public CredenciaisInvalidasException() {
        super("E-mail ou senha inválidos");
    }
}
