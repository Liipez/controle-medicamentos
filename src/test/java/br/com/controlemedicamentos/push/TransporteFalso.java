package br.com.controlemedicamentos.push;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Serviço de push falso dos testes: anota o que seria entregue e responde o status escolhido. */
public class TransporteFalso implements TransportePush {

    public record Entregue(String endpoint, String payload) {
    }

    private final List<Entregue> entregues = new ArrayList<>();
    private final Map<String, Integer> respostas = new HashMap<>();

    @Override
    public int enviar(InscricaoPush inscricao, String payload) {
        int status = respostas.getOrDefault(inscricao.getEndpoint(), 201);
        if (status / 100 == 2) {
            entregues.add(new Entregue(inscricao.getEndpoint(), payload));
        }
        return status;
    }

    public void responder(String endpoint, int status) {
        respostas.put(endpoint, status);
    }

    public List<Entregue> entregues() {
        return List.copyOf(entregues);
    }

    public void limpar() {
        entregues.clear();
        respostas.clear();
    }
}
