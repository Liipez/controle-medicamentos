package br.com.controlemedicamentos.notificacao;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** A cada 30 segundos, envia o que estiver reservado. */
@Component
@ConditionalOnProperty(name = "app.agendamento.habilitado", havingValue = "true", matchIfMissing = true)
public class DespachoNotificacoesJob {

    private static final Logger log = LoggerFactory.getLogger(DespachoNotificacoesJob.class);

    private final DespachoNotificacoes despacho;

    public DespachoNotificacoesJob(DespachoNotificacoes despacho) {
        this.despacho = despacho;
    }

    @Scheduled(fixedDelayString = "${app.notificacoes.despacho-intervalo:PT30S}")
    @SchedulerLock(name = "despacharNotificacoes", lockAtMostFor = "PT5M")
    public void executar() {
        int enviadas = 0;
        for (UUID id : despacho.pendentes()) {
            if (despacho.despachar(id)) {
                enviadas++;
            }
        }
        if (enviadas > 0) {
            log.info("{} notificações enviadas", enviadas);
        }
    }
}
