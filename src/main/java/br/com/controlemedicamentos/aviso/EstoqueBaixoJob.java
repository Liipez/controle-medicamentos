package br.com.controlemedicamentos.aviso;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Uma vez por dia, de manhã, confere os estoques. */
@Component
@ConditionalOnProperty(name = "app.agendamento.habilitado", havingValue = "true", matchIfMissing = true)
public class EstoqueBaixoJob {

    private static final Logger log = LoggerFactory.getLogger(EstoqueBaixoJob.class);

    private final EstoqueBaixoService estoqueBaixo;

    public EstoqueBaixoJob(EstoqueBaixoService estoqueBaixo) {
        this.estoqueBaixo = estoqueBaixo;
    }

    @Scheduled(cron = "${app.avisos.cron-estoque:0 7 9 * * *}", zone = "America/Sao_Paulo")
    @SchedulerLock(name = "estoqueBaixo", lockAtMostFor = "PT30M")
    public void executar() {
        log.info("Verificação de estoque: {} avisos reservados", estoqueBaixo.verificar());
    }
}
