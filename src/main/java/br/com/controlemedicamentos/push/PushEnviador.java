package br.com.controlemedicamentos.push;

import br.com.controlemedicamentos.notificacao.CanalNotificacao;
import br.com.controlemedicamentos.notificacao.EnviadorNotificacao;
import br.com.controlemedicamentos.usuario.Usuario;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Canal PUSH: o aviso aparece no celular, como uma mensagem. Vai para todos os aparelhos que a
 * pessoa inscreveu. Só existe se app.notificacoes.push.habilitado=true.
 */
@Component
@ConditionalOnProperty(name = "app.notificacoes.push.habilitado", havingValue = "true")
public class PushEnviador implements EnviadorNotificacao {

    private static final Logger log = LoggerFactory.getLogger(PushEnviador.class);

    private final InscricaoPushRepository inscricoes;
    private final TransportePush transporte;
    private final ObjectMapper json;

    public PushEnviador(InscricaoPushRepository inscricoes, TransportePush transporte, ObjectMapper json) {
        this.inscricoes = inscricoes;
        this.transporte = transporte;
        this.json = json;
    }

    @Override
    public CanalNotificacao canal() {
        return CanalNotificacao.PUSH;
    }

    @Override
    public boolean alcanca(Usuario destinatario) {
        return destinatario.isAtivo() && inscricoes.existsByUsuarioId(destinatario.getId());
    }

    /**
     * Conta como enviado se pelo menos um aparelho recebeu. Aparelho que o serviço diz que não existe
     * mais (404/410) é apagado. Se nenhum recebeu e algum falhou por outro motivo, lança para tentar de novo.
     */
    @Override
    public void enviar(Usuario destinatario, String assunto, String texto) {
        String payload = payload(assunto, texto);
        boolean algumRecebeu = false;
        String erro = null;
        for (InscricaoPush inscricao : inscricoes.findByUsuarioId(destinatario.getId())) {
            try {
                int status = transporte.enviar(inscricao, payload);
                if (status / 100 == 2) {
                    algumRecebeu = true;
                } else if (status == 404 || status == 410) {
                    log.info("Aparelho {} não existe mais: inscrição apagada", inscricao.getId());
                    inscricoes.delete(inscricao);
                } else {
                    erro = "Serviço de push respondeu " + status;
                }
            } catch (RuntimeException e) {
                erro = e.getMessage();
            }
        }
        if (!algumRecebeu && erro != null) {
            throw new IllegalStateException(erro);
        }
    }

    /**
     * No formato que o service worker do Angular entende: mostra a notificação e, ao tocar,
     * abre o app na tela inicial (que decide entre a tela grande e o Hoje).
     */
    private String payload(String assunto, String texto) {
        Map<String, Object> notificacao = Map.of(
                "title", assunto,
                "body", texto,
                "icon", "/icons/icon-192.png",
                "badge", "/icons/icon-192.png",
                "tag", assunto,
                "data", Map.of("onActionClick", Map.of("default",
                        Map.of("operation", "navigateLastFocusedOrOpen", "url", "/"))));
        try {
            return json.writeValueAsString(Map.of("notification", notificacao));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
