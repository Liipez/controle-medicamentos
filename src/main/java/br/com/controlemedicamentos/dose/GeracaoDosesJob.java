package br.com.controlemedicamentos.dose;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Roda de madrugada e estende a janela de doses de todas as posologias ativas.
 * O ShedLock garante que, com várias instâncias da API, só uma rode o job.
 */
@Component
@ConditionalOnProperty(name = "app.agendamento.habilitado", havingValue = "true", matchIfMissing = true)
public class GeracaoDosesJob {

    private static final Logger log = LoggerFactory.getLogger(GeracaoDosesJob.class);

    private final GeradorDeDosesService gerador;

    public GeracaoDosesJob(GeradorDeDosesService gerador) {
        this.gerador = gerador;
    }

    @Scheduled(cron = "${app.doses.cron-geracao:0 15 3 * * *}", zone = "America/Sao_Paulo")
    @SchedulerLock(name = "gerarDoses", lockAtMostFor = "PT30M")
    public void executar() {
        int total = 0;
        int falhas = 0;
        for (UUID id : gerador.posologiasPendentes()) {
            try {
                // Uma transação por posologia: um erro não desfaz as outras.
                total += gerador.gerarParaPosologia(id);
            } catch (RuntimeException e) {
                falhas++;
                log.error("Falha ao gerar doses da posologia {}", id, e);
            }
        }
        log.info("Geração de doses concluída: {} doses criadas, {} falhas", total, falhas);
    }
}
