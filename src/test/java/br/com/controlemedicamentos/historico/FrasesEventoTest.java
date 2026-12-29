package br.com.controlemedicamentos.historico;

import br.com.controlemedicamentos.medicamento.UnidadeMedida;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class FrasesEventoTest {

    static final ZoneId SP = ZoneId.of("America/Sao_Paulo");
    static final String REMEDIO = "Losartana 50 mg";
    /** 08:00 em São Paulo. */
    static final Instant OITO = Instant.parse("2026-12-26T11:00:00Z");
    static final Instant VINTE = Instant.parse("2026-12-26T23:00:00Z");

    static DetalheEvento qtd(String n, UnidadeMedida u) {
        return new DetalheEvento(REMEDIO, new BigDecimal(n), u, null, null);
    }

    static DetalheEvento hora(Instant h, String texto) {
        return new DetalheEvento(REMEDIO, null, null, h, texto);
    }

    static DetalheEvento texto(String t) {
        return new DetalheEvento(REMEDIO, null, null, null, t);
    }

    static String frase(TipoEvento tipo, String autor, DetalheEvento d) {
        return FrasesEvento.frase(tipo, autor, d, SP);
    }

    @Test
    void doses() {
        assertThat(frase(TipoEvento.DOSE_TOMADA, "Ana", qtd("1", UnidadeMedida.COMPRIMIDO)))
                .isEqualTo("Ana marcou Tomei: Losartana 50 mg (1 comprimido)");
        assertThat(frase(TipoEvento.DOSE_TOMADA, "Ana",
                new DetalheEvento(REMEDIO, BigDecimal.ONE, UnidadeMedida.COMPRIMIDO, null, "tomou às 07:40")))
                .isEqualTo("Ana marcou Tomei: Losartana 50 mg (1 comprimido), tomou às 07:40");
        assertThat(frase(TipoEvento.DOSE_PULADA, "Ana", hora(OITO, "enjoo")))
                .isEqualTo("Ana marcou Pulei: Losartana 50 mg das 08:00 (\"enjoo\")");
        assertThat(frase(TipoEvento.DOSE_PULADA, "Ana", hora(OITO, null)))
                .isEqualTo("Ana marcou Pulei: Losartana 50 mg das 08:00");
        assertThat(frase(TipoEvento.DOSE_DESFEITA, "Ana", hora(VINTE, null)))
                .isEqualTo("Ana desfez a marcação de Losartana 50 mg das 20:00");
        assertThat(frase(TipoEvento.DOSE_PERDIDA, null, hora(OITO, null)))
                .isEqualTo("Dose das 08:00 de Losartana 50 mg não foi marcada");
    }

    @Test
    void estoque() {
        assertThat(frase(TipoEvento.ESTOQUE_ENTRADA, "Ana", qtd("30", UnidadeMedida.COMPRIMIDO)))
                .isEqualTo("Ana comprou 30 comprimidos de Losartana 50 mg");
        assertThat(frase(TipoEvento.ESTOQUE_AJUSTE, "Ana", qtd("12", UnidadeMedida.COMPRIMIDO)))
                .isEqualTo("Ana corrigiu o estoque de Losartana 50 mg para 12 comprimidos");
    }

    @Test
    void remedioEReceita() {
        DetalheEvento d = texto(null);
        assertThat(frase(TipoEvento.REMEDIO_CADASTRADO, "Ana", d)).isEqualTo("Ana cadastrou o remédio Losartana 50 mg");
        assertThat(frase(TipoEvento.REMEDIO_EDITADO, "Ana", d)).isEqualTo("Ana editou o remédio Losartana 50 mg");
        assertThat(frase(TipoEvento.REMEDIO_PARADO, "Ana", d)).isEqualTo("Ana marcou que parou de tomar Losartana 50 mg");
        assertThat(frase(TipoEvento.REMEDIO_REATIVADO, "Ana", d)).isEqualTo("Ana marcou que voltou a tomar Losartana 50 mg");
        assertThat(frase(TipoEvento.RECEITA_CADASTRADA, "Ana", texto("08:00 e 20:00")))
                .isEqualTo("Ana cadastrou a receita de Losartana 50 mg: 08:00 e 20:00");
        assertThat(frase(TipoEvento.RECEITA_MUDOU, "Ana", texto("08:00 e 20:00")))
                .isEqualTo("Ana mudou a receita de Losartana 50 mg: 08:00 e 20:00");
        assertThat(frase(TipoEvento.RECEITA_ENCERRADA, "Ana", d)).isEqualTo("Ana encerrou a receita de Losartana 50 mg");
    }

    @Test
    void pessoasEPaciente() {
        DetalheEvento bia = new DetalheEvento(null, null, null, null, "bia@exemplo.com");
        assertThat(frase(TipoEvento.PESSOA_CONVIDADA, "Ana", bia)).isEqualTo("Ana convidou bia@exemplo.com");
        assertThat(frase(TipoEvento.PESSOA_REMOVIDA, "Ana", bia)).isEqualTo("Ana removeu bia@exemplo.com");
        assertThat(frase(TipoEvento.PESSOA_ENTROU, "Ana", DetalheEvento.nenhum()))
                .isEqualTo("Ana aceitou o convite e passou a ajudar");
        assertThat(frase(TipoEvento.PESSOA_SAIU, "Ana", DetalheEvento.nenhum())).isEqualTo("Ana saiu");
        assertThat(frase(TipoEvento.PACIENTE_EDITADO, "Ana", DetalheEvento.nenhum()))
                .isEqualTo("Ana editou os dados do paciente");
    }

    @Test
    void semAutorViraAlguem() {
        assertThat(frase(TipoEvento.ESTOQUE_ENTRADA, null, qtd("30", UnidadeMedida.COMPRIMIDO)))
                .isEqualTo("Alguém comprou 30 comprimidos de Losartana 50 mg");
        assertThat(frase(TipoEvento.REMEDIO_CADASTRADO, null, texto(null)))
                .isEqualTo("Alguém cadastrou o remédio Losartana 50 mg");
    }

    @Test
    void quantidadeQuebradaUsaVirgula() {
        assertThat(frase(TipoEvento.DOSE_TOMADA, "Ana", qtd("0.5", UnidadeMedida.COMPRIMIDO)))
                .isEqualTo("Ana marcou Tomei: Losartana 50 mg (0,5 comprimidos)");
    }
}
