package br.com.controlemedicamentos.compartilhado;

/** Vira HTTP 404. Usada também quando o usuário não tem acesso: assim não revelamos que o recurso existe. */
public class RecursoNaoEncontradoException extends RuntimeException {

    public RecursoNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
