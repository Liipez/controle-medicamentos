package br.com.controlemedicamentos.relatorio;

import br.com.controlemedicamentos.Cenario;
import br.com.controlemedicamentos.IntegracaoTest;
import br.com.controlemedicamentos.RelogioDeTeste;
import br.com.controlemedicamentos.auth.TokenService;
import br.com.controlemedicamentos.compartilhado.RegraNegocioException;
import br.com.controlemedicamentos.dose.Dose;
import br.com.controlemedicamentos.dose.DoseRepository;
import br.com.controlemedicamentos.paciente.Paciente;
import br.com.controlemedicamentos.paciente.PapelVinculo;
import br.com.controlemedicamentos.posologia.Posologia;
import br.com.controlemedicamentos.usuario.Usuario;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

import static br.com.controlemedicamentos.Cenario.sp;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Agora: 05/12/2026 às 10:00 em São Paulo. Período do relatório: 01 a 05/12.
 *
 * <pre>
 * Losartana   01/12 08:00 tomada · 01/12 20:00 pulada · 02/12 08:00 perdida · 05/12 20:00 por vir
 * Vitamina D  03/12 08:00 tomada
 * Fora do período: 30/11 08:00 (perdida) e 06/12 08:00 (por vir)
 * </pre>
 */
@IntegracaoTest
@AutoConfigureMockMvc
@Transactional
class RelatorioIT {

    @Autowired MockMvc mvc;
    @Autowired Cenario cenario;
    @Autowired TokenService tokens;
    @Autowired RelogioDeTeste relogio;
    @Autowired DoseRepository doses;
    @Autowired RelatorioService service;
    @Autowired RelatorioPdf pdf;

    Usuario felipe;
    Paciente maria;
    String tokenFelipe;

    @BeforeEach
    void setUp() {
        felipe = cenario.usuario("Felipe", "felipe@exemplo.com");
        maria = cenario.paciente("Dona Maria", felipe);
        tokenFelipe = tokens.gerar(felipe).accessToken();   // relógio real: o token precisa valer agora

        Posologia losartana = cenario.horarios(cenario.medicamento(maria, "Losartana 50mg"),
                LocalDate.of(2026, 11, 30), LocalTime.of(8, 0), LocalTime.of(20, 0));
        Posologia vitamina = cenario.horarios(cenario.medicamento(maria, "Vitamina D"),
                LocalDate.of(2026, 12, 3), LocalTime.of(8, 0));
        Instant agora = sp(2026, 12, 5, 10, 0);

        dose(losartana, sp(2026, 11, 30, 8, 0)).marcarPerdidaSeExpirou(agora);
        dose(losartana, sp(2026, 12, 1, 8, 0)).marcarTomada(felipe, sp(2026, 12, 1, 8, 10), agora);
        dose(losartana, sp(2026, 12, 1, 20, 0)).marcarPulada(felipe, "Pressão baixa", agora);
        dose(losartana, sp(2026, 12, 2, 8, 0)).marcarPerdidaSeExpirou(agora);
        dose(losartana, sp(2026, 12, 5, 20, 0));
        dose(losartana, sp(2026, 12, 6, 8, 0));
        dose(vitamina, sp(2026, 12, 3, 8, 0)).marcarTomada(felipe, sp(2026, 12, 3, 8, 0), agora);

        relogio.definir(agora);
    }

    @AfterEach
    void tearDown() {
        relogio.voltarAoNormal();
    }

    @Test
    void contaAsDosesDoPeriodoNoFusoDoPaciente() {
        RelatorioAdesao r = service.montar(felipe.getId(), maria.getId(), LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5));

        assertThat(r.geral()).isEqualTo(new ResumoAdesao(5, 2, 1, 1, 1));
        assertThat(r.geral().adesao().getAsDouble()).isEqualTo(0.5);   // 2 tomadas de 4 que já venceram

        assertThat(r.porMedicamento()).extracting(RelatorioAdesao.PorMedicamento::medicamento)
                .containsExactly("Losartana 50mg", "Vitamina D");
        assertThat(r.porMedicamento().get(0).resumo().adesao().getAsDouble()).isCloseTo(1.0 / 3, within(1e-9));
        assertThat(r.porMedicamento().get(1).resumo().adesao().getAsDouble()).isEqualTo(1.0);
    }

    @Test
    void semDatasPegaOsUltimos30Dias() {
        RelatorioAdesao r = service.montar(felipe.getId(), maria.getId(), null, null);

        assertThat(r.de()).isEqualTo(LocalDate.of(2026, 11, 6));
        assertThat(r.ate()).isEqualTo(LocalDate.of(2026, 12, 5));
        assertThat(r.geral().total()).isEqualTo(6);   // inclui 30/11, não inclui 06/12
    }

    @Test
    void periodoSemDosesNaoTemAdesao() {
        RelatorioAdesao r = service.montar(felipe.getId(), maria.getId(), LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31));

        assertThat(r.geral().total()).isZero();
        assertThat(r.geral().adesao()).isEmpty();
        assertThat(texto(pdf.gerar(r))).contains("Nenhuma dose agendada neste período");
    }

    @Test
    void periodoInvalido() {
        assertThatThrownBy(() -> service.montar(felipe.getId(), maria.getId(), LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 1)))
                .isInstanceOf(RegraNegocioException.class);
        assertThatThrownBy(() -> service.montar(felipe.getId(), maria.getId(), LocalDate.of(2025, 1, 1), LocalDate.of(2026, 12, 1)))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("366");
    }

    @Test
    void pdfTemOsNumerosEOAviso() {
        String texto = texto(pdf.gerar(service.montar(felipe.getId(), maria.getId(),
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5))));

        assertThat(texto).contains("Dona Maria", "01/12/2026 a 05/12/2026", "50%", "33%", "100%",
                "Losartana 50mg", "Vitamina D", "Pressão baixa", "08:10", "Não substitui orientação médica");
    }

    @Test
    void baixarPelaApi() throws Exception {
        byte[] corpo = mvc.perform(get("/api/pacientes/{id}/relatorio", maria.getId())
                        .param("de", "2026-12-01").param("ate", "2026-12-05")
                        .header("Authorization", "Bearer " + tokenFelipe))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"relatorio-adesao-2026-12-01-a-2026-12-05.pdf\""))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(new String(corpo, 0, 5)).isEqualTo("%PDF-");
    }

    @Test
    void familiarComVinculoTambemBaixa() throws Exception {
        Usuario ana = cenario.usuario("Ana", "ana@exemplo.com");
        cenario.vinculo(ana, maria, PapelVinculo.FAMILIAR, false, false);
        String token = tokenComRelogioReal(ana);

        mvc.perform(get("/api/pacientes/{id}/relatorio", maria.getId()).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void semVinculoRecebe404EmJson() throws Exception {
        String token = tokenComRelogioReal(cenario.usuario("Estranho", "estranho@exemplo.com"));

        mvc.perform(get("/api/pacientes/{id}/relatorio", maria.getId())
                        .header("Authorization", "Bearer " + token)
                        .accept(MediaType.APPLICATION_PDF))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void periodoInvalidoPelaApiRetorna422() throws Exception {
        mvc.perform(get("/api/pacientes/{id}/relatorio", maria.getId())
                        .param("de", "2026-12-05").param("ate", "2026-12-01")
                        .header("Authorization", "Bearer " + tokenFelipe)
                        .accept(MediaType.APPLICATION_PDF))
                .andExpect(status().isUnprocessableEntity());
    }

    private Dose dose(Posologia p, Instant quando) {
        return doses.save(new Dose(p, quando));
    }

    private String tokenComRelogioReal(Usuario u) {
        Instant congelado = relogio.instant();
        relogio.voltarAoNormal();
        try {
            return tokens.gerar(u).accessToken();
        } finally {
            relogio.definir(congelado);
        }
    }

    private static String texto(byte[] bytes) {
        try (PdfReader leitor = new PdfReader(bytes)) {
            PdfTextExtractor extrator = new PdfTextExtractor(leitor);
            StringBuilder sb = new StringBuilder();
            for (int pagina = 1; pagina <= leitor.getNumberOfPages(); pagina++) {
                sb.append(extrator.getTextFromPage(pagina)).append('\n');
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
