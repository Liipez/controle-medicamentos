package br.com.controlemedicamentos.historico;

import br.com.controlemedicamentos.notificacao.TextosNotificacao;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** A frase que o histórico mostra para cada evento ("Ana marcou Tomei: Losartana 50 mg (1 comprimido)"). */
public final class FrasesEvento {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private FrasesEvento() {
    }

    /** @param autor nome de quem fez; nulo quando a conta foi apagada ou foi o próprio sistema */
    public static String frase(TipoEvento tipo, String autor, DetalheEvento d, ZoneId fuso) {
        String quem = autor == null ? "Alguém" : autor;
        String rem = d.medicamento();
        return switch (tipo) {
            case DOSE_TOMADA -> quem + " marcou Tomei: " + rem + " (" + qtd(d) + ")"
                    + (d.texto() == null ? "" : ", " + d.texto());
            case DOSE_PULADA -> quem + " marcou Pulei: " + rem + " das " + hora(d.hora(), fuso)
                    + (d.texto() == null || d.texto().isBlank() ? "" : " (\"" + d.texto() + "\")");
            case DOSE_DESFEITA -> quem + " desfez a marcação de " + rem + " das " + hora(d.hora(), fuso);
            case DOSE_PERDIDA -> "Dose das " + hora(d.hora(), fuso) + " de " + rem + " não foi marcada";
            case ESTOQUE_ENTRADA -> quem + " comprou " + qtd(d) + " de " + rem;
            case ESTOQUE_AJUSTE -> quem + " corrigiu o estoque de " + rem + " para " + qtd(d);
            case REMEDIO_CADASTRADO -> quem + " cadastrou o remédio " + rem;
            case REMEDIO_EDITADO -> quem + " editou o remédio " + rem;
            case REMEDIO_PARADO -> quem + " marcou que parou de tomar " + rem;
            case REMEDIO_REATIVADO -> quem + " marcou que voltou a tomar " + rem;
            case RECEITA_CADASTRADA -> quem + " cadastrou a receita de " + rem + ": " + d.texto();
            case RECEITA_MUDOU -> quem + " mudou a receita de " + rem + ": " + d.texto();
            case RECEITA_ENCERRADA -> quem + " encerrou a receita de " + rem;
            case PESSOA_CONVIDADA -> quem + " convidou " + d.texto();
            case PESSOA_ENTROU -> quem + " aceitou o convite e passou a ajudar";
            case PESSOA_SAIU -> quem + " saiu";
            case PESSOA_REMOVIDA -> quem + " removeu " + d.texto();
            case PACIENTE_EDITADO -> quem + " editou os dados do paciente";
        };
    }

    /** "HH:mm" no fuso do paciente. */
    public static String hora(Instant instante, ZoneId fuso) {
        return instante == null ? "" : HORA.format(instante.atZone(fuso));
    }

    private static String qtd(DetalheEvento d) {
        return d.quantidade() == null || d.unidade() == null ? "" : TextosNotificacao.quantidade(d.quantidade(), d.unidade());
    }
}
