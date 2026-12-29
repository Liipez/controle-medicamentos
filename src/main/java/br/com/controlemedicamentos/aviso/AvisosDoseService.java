package br.com.controlemedicamentos.aviso;

import br.com.controlemedicamentos.dose.Dose;
import br.com.controlemedicamentos.dose.DoseRepository;
import br.com.controlemedicamentos.historico.DetalheEvento;
import br.com.controlemedicamentos.historico.HistoricoService;
import br.com.controlemedicamentos.historico.TipoEvento;
import br.com.controlemedicamentos.notificacao.NotificacaoService;
import br.com.controlemedicamentos.notificacao.TipoNotificacao;
import br.com.controlemedicamentos.paciente.StatusVinculo;
import br.com.controlemedicamentos.paciente.VinculoCuidado;
import br.com.controlemedicamentos.paciente.VinculoCuidadoRepository;
import br.com.controlemedicamentos.usuario.Usuario;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Os dois avisos ligados ao horário da dose:
 * <ul>
 *   <li><b>Lembrete</b>: no horário, avisa quem cuida das doses (pode registrar dose).</li>
 *   <li><b>Dose perdida</b>: passou a tolerância sem "tomei", marca PERDIDA e avisa
 *       quem recebe alertas (a família).</li>
 * </ul>
 * Os dois só RESERVAM notificações; o envio é do DespachoNotificacoes.
 */
@Service
public class AvisosDoseService {

    /** Menor tolerância permitida na posologia (ver CHECK no banco). */
    private static final Duration MENOR_TOLERANCIA = Duration.ofMinutes(5);

    private final DoseRepository doses;
    private final VinculoCuidadoRepository vinculos;
    private final NotificacaoService notificacoes;
    private final Clock relogio;
    private final Duration janelaLembrete;
    private final Duration maxAtrasoAlerta;

    private final HistoricoService historico;

    public AvisosDoseService(DoseRepository doses, VinculoCuidadoRepository vinculos,
                             NotificacaoService notificacoes, HistoricoService historico, Clock relogio,
                             @Value("${app.avisos.lembrete-janela:PT10M}") Duration janelaLembrete,
                             @Value("${app.avisos.alerta-perdida-max-atraso:PT24H}") Duration maxAtrasoAlerta) {
        this.doses = doses;
        this.vinculos = vinculos;
        this.notificacoes = notificacoes;
        this.historico = historico;
        this.relogio = relogio;
        this.janelaLembrete = janelaLembrete;
        this.maxAtrasoAlerta = maxAtrasoAlerta;
    }

    /**
     * Lembra as doses pendentes cujo horário chegou nos últimos minutos. A janela
     * (padrão 10 min) cobre atrasos do job; a chave única impede lembrar duas vezes.
     *
     * @return quantos lembretes foram reservados
     */
    @Transactional
    public int enviarLembretes() {
        Instant agora = relogio.instant();
        int total = 0;
        for (Dose dose : doses.findPendentesEntre(agora.minus(janelaLembrete), agora)) {
            List<Usuario> quemCuida = usuarios(vinculos.findByPacienteIdAndStatusAndPodeRegistrarDoseTrue(
                    dose.getPaciente().getId(), StatusVinculo.ATIVO));
            total += notificacoes.notificarDose(TipoNotificacao.LEMBRETE_DOSE, dose, quemCuida);
        }
        return total;
    }

    /** Doses que já passaram da tolerância sem confirmação. */
    @Transactional(readOnly = true)
    public List<UUID> dosesExpiradas() {
        Instant agora = relogio.instant();
        return doses.findPendentesAte(agora.minus(MENOR_TOLERANCIA)).stream()
                .filter(d -> d.expirou(agora))
                .map(Dose::getId)
                .toList();
    }

    /**
     * Marca uma dose como PERDIDA e avisa a família. Uma transação por dose: se o
     * cuidador marcar "tomei" ao mesmo tempo, o lock otimista faz esta falhar e a
     * dose fica como TOMADA, que é o certo.
     *
     * <p>Dose perdida há mais de 24h (ex.: servidor ficou fora do ar) só é marcada:
     * um alerta tão atrasado já não ajuda ninguém e só assusta.
     *
     * @return true se a dose foi marcada como perdida
     */
    @Transactional
    public boolean registrarPerdida(UUID doseId) {
        Instant agora = relogio.instant();
        Dose dose = doses.findById(doseId).orElse(null);
        if (dose == null || !dose.marcarPerdidaSeExpirou(agora)) {
            return false;
        }
        historico.registrar(dose.getPaciente(), TipoEvento.DOSE_PERDIDA, (Usuario) null, DetalheEvento.dose(dose, null), agora);
        Instant fimTolerancia = dose.getAgendadaPara().plus(Duration.ofMinutes(dose.getPosologia().getToleranciaMinutos()));
        if (Duration.between(fimTolerancia, agora).compareTo(maxAtrasoAlerta) <= 0) {
            List<Usuario> familia = usuarios(vinculos.findByPacienteIdAndStatusAndRecebeAlertasTrue(
                    dose.getPaciente().getId(), StatusVinculo.ATIVO));
            notificacoes.notificarDose(TipoNotificacao.DOSE_PERDIDA, dose, familia);
        }
        return true;
    }

    private static List<Usuario> usuarios(List<VinculoCuidado> vinculos) {
        return vinculos.stream().map(VinculoCuidado::getUsuario).toList();
    }
}
