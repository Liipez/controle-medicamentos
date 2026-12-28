package br.com.controlemedicamentos.push;

/** Entrega uma mensagem a um aparelho pelo serviço de push dele. */
public interface TransportePush {

    /** @return o status HTTP que o serviço de push respondeu (201 = aceito; 404/410 = aparelho não existe mais) */
    int enviar(InscricaoPush inscricao, String payload);
}
