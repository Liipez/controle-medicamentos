package br.com.controlemedicamentos.relatorio;

import br.com.controlemedicamentos.dose.Dose;
import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.notificacao.TextosNotificacao;
import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Desenha o {@link RelatorioAdesao} num PDF A4 para levar à consulta médica. */
@Component
public class RelatorioPdf {

    private static final Locale PT_BR = Locale.of("pt", "BR");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy", PT_BR);
    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", PT_BR);
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm", PT_BR);

    private static final Color CINZA = new Color(0x55, 0x55, 0x55);
    private static final Color FUNDO_CABECALHO = new Color(0xE8, 0xEE, 0xF4);

    private static final Font TITULO = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
    private static final Font SUBTITULO = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12);
    private static final Font NORMAL = FontFactory.getFont(FontFactory.HELVETICA, 10);
    private static final Font NEGRITO = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);
    private static final Font PEQUENA = FontFactory.getFont(FontFactory.HELVETICA, 8, CINZA);

    public byte[] gerar(RelatorioAdesao r) {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 40, 40, 40, 40);
        PdfWriter.getInstance(doc, saida);
        doc.addTitle("Relatório de adesão - " + r.paciente());
        doc.addCreator("Controle de Medicamentos");
        doc.open();

        doc.add(new Paragraph("Relatório de adesão ao tratamento", TITULO));
        doc.add(new Paragraph("Paciente: " + r.paciente(), SUBTITULO));
        doc.add(new Paragraph("Período: " + DATA.format(r.de()) + " a " + DATA.format(r.ate()), NORMAL));
        doc.add(new Paragraph("Gerado por " + r.geradoPor() + " em "
                + DATA_HORA.format(r.geradoEm().atZone(r.fuso())) + " (horário de " + r.fuso().getId() + ")", PEQUENA));

        doc.add(secao("Resumo"));
        if (r.doses().isEmpty()) {
            doc.add(new Paragraph("Nenhuma dose agendada neste período.", NORMAL));
        } else {
            doc.add(tabelaResumo(r));
            doc.add(secao("Por medicamento"));
            doc.add(tabelaPorMedicamento(r));
            doc.add(secao("Todas as doses"));
            doc.add(tabelaDoses(r));
        }

        Paragraph aviso = new Paragraph("Este relatório mostra o que foi registrado no aplicativo pelos cuidadores. "
                + "Não substitui orientação médica.", PEQUENA);
        aviso.setSpacingBefore(16);
        doc.add(aviso);

        doc.close();
        return saida.toByteArray();
    }

    private static Paragraph secao(String titulo) {
        Paragraph p = new Paragraph(titulo, SUBTITULO);
        p.setSpacingBefore(14);
        p.setSpacingAfter(6);
        return p;
    }

    private static PdfPTable tabelaResumo(RelatorioAdesao r) {
        ResumoAdesao g = r.geral();
        PdfPTable t = tabela(new float[]{3, 1});
        linhaResumo(t, "Adesão", adesao(g));
        linhaResumo(t, "Doses no período", String.valueOf(g.total()));
        linhaResumo(t, "Tomadas", String.valueOf(g.tomadas()));
        linhaResumo(t, "Puladas (com motivo)", String.valueOf(g.puladas()));
        linhaResumo(t, "Não confirmadas (perdidas)", String.valueOf(g.perdidas()));
        linhaResumo(t, "Ainda por vir", String.valueOf(g.pendentes()));
        t.setWidthPercentage(60);
        t.setHorizontalAlignment(Element.ALIGN_LEFT);
        return t;
    }

    private static void linhaResumo(PdfPTable t, String rotulo, String valor) {
        t.addCell(celula(rotulo, NORMAL));
        PdfPCell c = celula(valor, NEGRITO);
        c.setHorizontalAlignment(Element.ALIGN_RIGHT);
        t.addCell(c);
    }

    private static PdfPTable tabelaPorMedicamento(RelatorioAdesao r) {
        PdfPTable t = tabela(new float[]{4, 1.3f, 1.3f, 1.3f, 1.3f, 1.5f});
        cabecalho(t, "Medicamento", "Tomadas", "Puladas", "Perdidas", "Por vir", "Adesão");
        for (RelatorioAdesao.PorMedicamento m : r.porMedicamento()) {
            ResumoAdesao s = m.resumo();
            t.addCell(celula(m.medicamento(), NORMAL));
            numero(t, s.tomadas());
            numero(t, s.puladas());
            numero(t, s.perdidas());
            numero(t, s.pendentes());
            PdfPCell c = celula(adesao(s), NEGRITO);
            c.setHorizontalAlignment(Element.ALIGN_RIGHT);
            t.addCell(c);
        }
        return t;
    }

    private static PdfPTable tabelaDoses(RelatorioAdesao r) {
        PdfPTable t = tabela(new float[]{1.7f, 0.9f, 3.3f, 1.8f, 2.1f, 2.8f});
        cabecalho(t, "Dia", "Hora", "Medicamento", "Quantidade", "Situação", "Observação");
        t.setHeaderRows(1);   // repete o cabeçalho em cada página
        for (Dose d : r.doses()) {
            ZonedDateTime quando = d.getAgendadaPara().atZone(r.fuso());
            Medicamento med = d.getPosologia().getMedicamento();
            t.addCell(celula(DATA.format(quando), NORMAL));
            t.addCell(celula(HORA.format(quando), NORMAL));
            t.addCell(celula(med.getNome(), NORMAL));
            t.addCell(celula(TextosNotificacao.quantidade(d.getQuantidade(), med), NORMAL));
            t.addCell(celula(situacao(d, r), NORMAL));
            t.addCell(celula(d.getObservacao() == null ? "" : d.getObservacao(), PEQUENA));
        }
        return t;
    }

    private static String situacao(Dose d, RelatorioAdesao r) {
        return switch (d.getStatus()) {
            case TOMADA -> d.getTomadaEm() == null ? "Tomada"
                    : "Tomada " + HORA.format(d.getTomadaEm().atZone(r.fuso()));
            case PULADA -> "Pulada";
            case PERDIDA -> "Não confirmada";
            case PENDENTE -> "Por vir";
        };
    }

    private static String adesao(ResumoAdesao s) {
        return s.adesao().isPresent() ? Math.round(s.adesao().getAsDouble() * 100) + "%" : "—";
    }

    private static PdfPTable tabela(float[] larguras) {
        PdfPTable t = new PdfPTable(larguras);
        t.setWidthPercentage(100);
        return t;
    }

    private static void cabecalho(PdfPTable t, String... titulos) {
        for (String titulo : titulos) {
            PdfPCell c = celula(titulo, NEGRITO);
            c.setBackgroundColor(FUNDO_CABECALHO);
            t.addCell(c);
        }
    }

    private static void numero(PdfPTable t, int n) {
        PdfPCell c = celula(String.valueOf(n), NORMAL);
        c.setHorizontalAlignment(Element.ALIGN_RIGHT);
        t.addCell(c);
    }

    private static PdfPCell celula(String texto, Font fonte) {
        PdfPCell c = new PdfPCell(new Phrase(new Chunk(texto, fonte)));
        c.setPadding(4);
        c.setBorderColor(new Color(0xCC, 0xCC, 0xCC));
        return c;
    }
}
