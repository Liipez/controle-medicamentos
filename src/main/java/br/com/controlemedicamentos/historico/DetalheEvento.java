package br.com.controlemedicamentos.historico;

import br.com.controlemedicamentos.dose.Dose;
import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.medicamento.UnidadeMedida;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * O "retrato" do que o evento precisa mostrar, tirado na hora da ação.
 *
 * @param medicamento nome + concentração ("Losartana 50 mg")
 * @param hora        horário agendado da dose, quando o evento é de uma dose
 * @param texto       motivo do Pulei, horários da receita, quem entrou ou saiu
 */
public record DetalheEvento(String medicamento, BigDecimal quantidade, UnidadeMedida unidade, Instant hora,
                            String texto) {

    public static DetalheEvento nenhum() {
        return new DetalheEvento(null, null, null, null, null);
    }

    public static DetalheEvento texto(String texto) {
        return new DetalheEvento(null, null, null, null, texto);
    }

    public static DetalheEvento remedio(Medicamento m) {
        return new DetalheEvento(nomeDe(m), null, null, null, null);
    }

    public static DetalheEvento remedio(Medicamento m, String texto) {
        return new DetalheEvento(nomeDe(m), null, null, null, texto);
    }

    public static DetalheEvento estoque(Medicamento m, BigDecimal quantidade) {
        return new DetalheEvento(nomeDe(m), quantidade, m.getUnidade(), null, null);
    }

    public static DetalheEvento dose(Dose d, String texto) {
        Medicamento m = d.getPosologia().getMedicamento();
        return new DetalheEvento(nomeDe(m), d.getQuantidade(), m.getUnidade(), d.getAgendadaPara(), texto);
    }

    static String nomeDe(Medicamento m) {
        String c = m.getConcentracao();
        return c == null || c.isBlank() ? m.getNome() : m.getNome() + " " + c;
    }
}
