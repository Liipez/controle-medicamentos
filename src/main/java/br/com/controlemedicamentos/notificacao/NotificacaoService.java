package br.com.controlemedicamentos.notificacao;

import br.com.controlemedicamentos.dose.Dose;
import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.usuario.Usuario;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

/**
 * Ponto de entrada para "avise fulano sobre tal coisa".
 *
 * <p>Este serviço NÃO envia nada: ele só RESERVA a notificação na tabela (outbox),
 * com uma chave única. Quem envia é o {@link DespachoNotificacoes}, separado.
 * Vantagens:
 * <ul>
 *   <li>pedir o mesmo aviso duas vezes não duplica (a chave única barra);</li>
 *   <li>se o e-mail falhar, o aviso fica guardado e é reenviado depois;</li>
 *   <li>se a transação de quem pediu der erro, a reserva some junto e nada é enviado.</li>
 * </ul>
 */
@Service
public class NotificacaoService {

    private final NotificacaoRepository notificacoes;
    private final List<EnviadorNotificacao> enviadores;

    public NotificacaoService(NotificacaoRepository notificacoes, List<EnviadorNotificacao> enviadores) {
        this.notificacoes = notificacoes;
        this.enviadores = enviadores;
    }

    /** Lembrete ou alerta de dose perdida. @return quantos avisos novos foram reservados */
    @Transactional
    public int notificarDose(TipoNotificacao tipo, Dose dose, Collection<Usuario> destinatarios) {
        if (tipo == TipoNotificacao.ESTOQUE_BAIXO) {
            throw new IllegalArgumentException("Use notificarEstoqueBaixo");
        }
        int reservados = 0;
        for (Usuario destinatario : destinatarios) {
            for (EnviadorNotificacao enviador : canaisPara(destinatario)) {
                String chave = Notificacao.chaveDose(tipo, dose.getId(), destinatario.getId(), enviador.canal());
                reservados += notificacoes.inserirSeNaoExistir(chave, tipo.name(), enviador.canal().name(),
                        destinatario.getId(), dose.getId(), null);
            }
        }
        return reservados;
    }

    /** No máximo um aviso de estoque baixo por dia, por pessoa e canal. */
    @Transactional
    public int notificarEstoqueBaixo(Medicamento medicamento, Collection<Usuario> destinatarios, LocalDate dia) {
        int reservados = 0;
        for (Usuario destinatario : destinatarios) {
            for (EnviadorNotificacao enviador : canaisPara(destinatario)) {
                String chave = Notificacao.chaveEstoqueBaixo(medicamento.getId(), destinatario.getId(),
                        enviador.canal(), dia);
                reservados += notificacoes.inserirSeNaoExistir(chave, TipoNotificacao.ESTOQUE_BAIXO.name(),
                        enviador.canal().name(), destinatario.getId(), null, medicamento.getId());
            }
        }
        return reservados;
    }

    private List<EnviadorNotificacao> canaisPara(Usuario destinatario) {
        return enviadores.stream().filter(e -> e.alcanca(destinatario)).toList();
    }
}
