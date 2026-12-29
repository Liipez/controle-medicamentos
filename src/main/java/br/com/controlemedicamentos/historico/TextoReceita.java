package br.com.controlemedicamentos.historico;

import br.com.controlemedicamentos.posologia.Posologia;
import br.com.controlemedicamentos.posologia.TipoPosologia;

import java.time.format.DateTimeFormatter;
import java.util.List;

/** Como a receita aparece no histórico: "08:00 e 20:00" ou "de 8 em 8 horas" (igual à cópia do passado). */
public final class TextoReceita {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private TextoReceita() {
    }

    public static String de(Posologia p) {
        if (p.getTipo() == TipoPosologia.INTERVALO) {
            return "de " + p.getIntervaloHoras() + " em " + p.getIntervaloHoras() + " horas";
        }
        List<String> horas = p.getHorarios().stream().map(HORA::format).toList();
        if (horas.size() == 1) {
            return horas.get(0);
        }
        return String.join(", ", horas.subList(0, horas.size() - 1)) + " e " + horas.get(horas.size() - 1);
    }
}
