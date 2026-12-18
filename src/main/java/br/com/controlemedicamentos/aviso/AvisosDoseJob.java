package br.com.controlemedicamentos.aviso;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** A cada minuto: lembra as doses da hora e detecta as perdidas. */
@Component
@ConditionalOnProperty(name = "app.agendamento.habilitado", havingValue = "true", matchIfMissing = true)
public class AvisosDoseJob {

    private static final Logger log = LoggerFactory.getLogger(AvisosDoseJob.class);

    private final AvisosDoseService avisos;

    public AvisosDoseJob(AvisosDoseService avisos) {
        this.avisos = avisos;
    }

    @Scheduled(fixedDelayString = "PT1M", initialDelayString = "PT15S")
    @SchedulerLock(name = "lembretesDose", lockAtMostFor = "PT5M")
    public void lembrar() {
        int reservados = avisos.enviarLembretes();
        if (reservados > 0) {
            log.info("{} lembretes de dose reservados", reservados);
        }
    }

    @Scheduled(fixedDelayString = "PT1M", initialDelayString = "PT45S")
    @SchedulerLock(name = "dosesPerdidas", lockAtMostFor = "PT5M")
    public void detectarPerdidas() {
        int perdidas = 0;
        for (UUID id : avisos.dosesExpiradas()) {
            try {
                if (avisos.registrarPerdida(id)) {
                    perdidas++;
                }
            } catch (OptimisticLockingFailureException e) {
                // O cuidador registrou a dose no mesmo instante: o registro dele vale.
                log.debug("Dose {} foi registrada enquanto o job a processava", id);
            }
        }
        if (perdidas > 0) {
            log.info("{} doses marcadas como perdidas", perdidas);
        }
    }
}
