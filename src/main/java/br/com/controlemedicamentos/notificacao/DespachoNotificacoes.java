package br.com.controlemedicamentos.notificacao;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * O "carteiro": pega as notificações reservadas (PENDENTE) ou que falharam
 * (FALHOU, até o limite de tentativas) e envia pelo canal de cada uma.
 */
@Service
public class DespachoNotificacoes {

    private static final Logger log = LoggerFactory.getLogger(DespachoNotificacoes.class);

    private final NotificacaoRepository notificacoes;
    private final Map<CanalNotificacao, EnviadorNotificacao> enviadores;
    private final TextosNotificacao textos;
    private final Clock relogio;
    private final int maxTentativas;

    public DespachoNotificacoes(NotificacaoRepository notificacoes, List<EnviadorNotificacao> enviadores,
                                TextosNotificacao textos, Clock relogio,
                                @Value("${app.notificacoes.max-tentativas:5}") int maxTentativas) {
        this.notificacoes = notificacoes;
        this.enviadores = enviadores.stream().collect(Collectors.toMap(EnviadorNotificacao::canal, Function.identity()));
        this.textos = textos;
        this.relogio = relogio;
        this.maxTentativas = maxTentativas;
    }

    @Transactional(readOnly = true)
    public List<UUID> pendentes() {
        return notificacoes.findTop50ByStatusInAndTentativasLessThanOrderByCriadaEm(
                        List.of(StatusNotificacao.PENDENTE, StatusNotificacao.FALHOU), maxTentativas)
                .stream().map(Notificacao::getId).toList();
    }

    /**
     * Envia uma notificação. Uma transação por notificação: a falha de uma não
     * atrapalha as outras. @return true se enviou
     */
    @Transactional
    public boolean despachar(UUID id) {
        Notificacao n = notificacoes.findById(id).orElse(null);
        if (n == null || n.getStatus() == StatusNotificacao.ENVIADA) {
            return false;
        }
        EnviadorNotificacao enviador = enviadores.get(n.getCanal());
        if (enviador == null) {
            n.registrarFalha("Canal " + n.getCanal() + " não está configurado");
            return false;
        }
        try {
            TextosNotificacao.Texto texto = textos.montar(n);
            enviador.enviar(n.getDestinatario(), texto.assunto(), texto.corpo());
            n.marcarEnviada(relogio.instant());
            return true;
        } catch (RuntimeException e) {
            log.warn("Falha ao enviar notificação {} (tentativa {}): {}", id, n.getTentativas() + 1, e.getMessage());
            n.registrarFalha(e.getMessage());
            return false;
        }
    }
}
