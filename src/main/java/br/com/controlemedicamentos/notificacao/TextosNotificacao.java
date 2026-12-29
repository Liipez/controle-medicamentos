package br.com.controlemedicamentos.notificacao;

import br.com.controlemedicamentos.dose.Dose;
import br.com.controlemedicamentos.medicamento.Estoque;
import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.medicamento.UnidadeMedida;
import br.com.controlemedicamentos.paciente.Paciente;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Monta assunto e texto de cada tipo de aviso, sempre no horário local do paciente. */
@Component
public class TextosNotificacao {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DIA_HORA = DateTimeFormatter.ofPattern("dd/MM 'às' HH:mm", new Locale("pt", "BR"));

    private final ConsultaEstoque consultaEstoque;

    public TextosNotificacao(ConsultaEstoque consultaEstoque) {
        this.consultaEstoque = consultaEstoque;
    }

    public record Texto(String assunto, String corpo) {
    }

    public Texto montar(Notificacao n) {
        return switch (n.getTipo()) {
            case LEMBRETE_DOSE -> lembrete(n.getDose());
            case DOSE_PERDIDA -> dosePerdida(n.getDose());
            case ESTOQUE_BAIXO -> estoqueBaixo(n.getMedicamento());
        };
    }

    private Texto lembrete(Dose dose) {
        Medicamento med = dose.getPosologia().getMedicamento();
        Paciente paciente = dose.getPaciente();
        String hora = local(dose, paciente).format(HORA);
        return new Texto(
                "⏰ " + hora + " · " + med.getNome() + " de " + paciente.getNome(),
                "Está na hora do remédio de " + paciente.getNome() + ":\n\n"
                        + "  " + med.getNome() + " · " + quantidade(dose.getQuantidade(), med) + " às " + hora + "\n\n"
                        + "Depois de tomar, marque a dose como tomada no app.");
    }

    private Texto dosePerdida(Dose dose) {
        Medicamento med = dose.getPosologia().getMedicamento();
        Paciente paciente = dose.getPaciente();
        String quando = local(dose, paciente).format(DIA_HORA);
        return new Texto(
                "⚠️ Dose não confirmada: " + med.getNome() + " de " + paciente.getNome(),
                "A dose de " + med.getNome() + " (" + quantidade(dose.getQuantidade(), med) + ") de "
                        + paciente.getNome() + ", marcada para " + quando + ", não foi confirmada como tomada.\n\n"
                        + "Vale verificar com quem está com " + paciente.getNome() + ".\n"
                        + "Se ela foi tomada, registre no app para manter o histórico correto.");
    }

    private Texto estoqueBaixo(Medicamento med) {
        Paciente paciente = med.getPaciente();
        Estoque estoque = consultaEstoque.estoqueDe(med);
        String situacao;
        if (estoque == null || estoque.getQuantidade().signum() == 0) {
            situacao = "acabou";
        } else {
            String dias = consultaEstoque.diasRestantes(med)
                    .map(d -> d == 0 ? " (acaba hoje)" : " (cerca de " + d + (d == 1 ? " dia" : " dias") + ")")
                    .orElse("");
            situacao = "está acabando: restam " + quantidade(estoque.getQuantidade(), med) + dias;
        }
        return new Texto(
                "📦 Estoque acabando: " + med.getNome() + " de " + paciente.getNome(),
                "O estoque de " + med.getNome() + " de " + paciente.getNome() + " " + situacao + ".\n\n"
                        + "Providencie uma nova caixa e registre a entrada no app.");
    }

    private static ZonedDateTime local(Dose dose, Paciente paciente) {
        return dose.getAgendadaPara().atZone(paciente.getFusoHorario());
    }

    public static String quantidade(BigDecimal qtd, Medicamento med) {
        return quantidade(qtd, med.getUnidade());
    }

    public static String quantidade(BigDecimal qtd, UnidadeMedida unidadeMedida) {
        String numero = qtd.stripTrailingZeros().toPlainString().replace('.', ',');
        boolean plural = qtd.compareTo(BigDecimal.ONE) != 0;
        String unidade = switch (unidadeMedida) {
            case COMPRIMIDO -> plural ? "comprimidos" : "comprimido";
            case CAPSULA -> plural ? "cápsulas" : "cápsula";
            case ML -> "mL";
            case GOTA -> plural ? "gotas" : "gota";
            case APLICACAO -> plural ? "aplicações" : "aplicação";
            case SACHE -> plural ? "sachês" : "sachê";
            case UNIDADE -> plural ? "unidades" : "unidade";
        };
        return numero + " " + unidade;
    }
}
