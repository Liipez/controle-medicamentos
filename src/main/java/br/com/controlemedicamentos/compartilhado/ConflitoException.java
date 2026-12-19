package br.com.controlemedicamentos.compartilhado;

/** Vira HTTP 409: o pedido bate de frente com algo que já existe. */
public class ConflitoException extends RuntimeException {

    public ConflitoException(String mensagem) {
        super(mensagem);
    }
}
