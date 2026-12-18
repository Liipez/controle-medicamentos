package br.com.controlemedicamentos.compartilhado;

/** Vira HTTP 403: o usuário vê o recurso, mas não tem permissão para esta ação. */
public class AcessoNegadoException extends RuntimeException {

    public AcessoNegadoException(String mensagem) {
        super(mensagem);
    }
}
