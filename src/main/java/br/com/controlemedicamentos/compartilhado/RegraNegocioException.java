package br.com.controlemedicamentos.compartilhado;

/** Violação de uma regra do domínio (ex.: marcar como tomada uma dose já pulada). */
public class RegraNegocioException extends RuntimeException {

    public RegraNegocioException(String mensagem) {
        super(mensagem);
    }
}
