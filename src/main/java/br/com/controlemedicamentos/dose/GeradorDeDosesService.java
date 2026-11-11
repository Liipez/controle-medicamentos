package br.com.controlemedicamentos.dose;

import br.com.controlemedicamentos.posologia.CalculadoraHorarios;
import br.com.controlemedicamentos.posologia.Posologia;
import br.com.controlemedicamentos.posologia.PosologiaRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Janela deslizante de doses: garante que cada posologia ativa tenha doses
 * criadas até "agora + N dias".
 *
 * <p>Continua de onde parou ({@code dosesGeradasAte}) e usa insert idempotente,
 * então pode ser chamado quantas vezes quiser: nunca duplica.
 */
@Service
public class GeradorDeDosesService {

    private final PosologiaRepository posologias;
    private final DoseRepository doses;
    private final Clock relogio;
    private final Duration janela;

    public GeradorDeDosesService(PosologiaRepository posologias, DoseRepository doses, Clock relogio,
                                 @Value("${app.doses.janela-dias:7}") int janelaDias) {
        this.posologias = posologias;
        this.doses = doses;
        this.relogio = relogio;
        this.janela = Duration.ofDays(janelaDias);
    }

    /**
     * Gera as doses que faltam para uma posologia. Chamar ao criar a posologia
     * (para as doses aparecerem na hora) e no job diário.
     *
     * @return quantas doses novas foram criadas
     */
    @Transactional
    public int gerarParaPosologia(UUID posologiaId) {
        Posologia posologia = posologias.findById(posologiaId).orElseThrow();
        if (!posologia.isAtiva()) {
            return 0;
        }

        Instant agora = relogio.instant();
        Instant ate = agora.plus(janela);
        // Primeira vez: começa de agora (não cria doses no passado).
        // Depois: continua exatamente de onde a última geração parou.
        Instant de = posologia.getDosesGeradasAte() == null ? agora : posologia.getDosesGeradasAte();
        if (!de.isBefore(ate)) {
            return 0;
        }

        UUID pacienteId = posologia.getMedicamento().getPaciente().getId();
        int criadas = 0;
        for (Instant horario : CalculadoraHorarios.horariosEntre(posologia, de, ate)) {
            criadas += doses.inserirSeNaoExistir(posologia.getId(), pacienteId, horario,
                    posologia.getQuantidadePorDose());
        }
        posologia.registrarDosesGeradasAte(ate);
        return criadas;
    }

    /** IDs das posologias cuja janela ainda não chega até agora + N dias. */
    @Transactional(readOnly = true)
    public List<UUID> posologiasPendentes() {
        Instant limite = relogio.instant().plus(janela);
        return posologias.findPrecisandoGerarDosesAte(limite).stream().map(Posologia::getId).toList();
    }
}
