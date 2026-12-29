package br.com.controlemedicamentos.historico;

import br.com.controlemedicamentos.Cenario;
import br.com.controlemedicamentos.IntegracaoTest;
import br.com.controlemedicamentos.RelogioDeTeste;
import br.com.controlemedicamentos.auth.TokenService;
import br.com.controlemedicamentos.aviso.AvisosDoseService;
import br.com.controlemedicamentos.dose.Dose;
import br.com.controlemedicamentos.dose.DoseRepository;
import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.paciente.Paciente;
import br.com.controlemedicamentos.posologia.Posologia;
import br.com.controlemedicamentos.usuario.Usuario;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;

import static br.com.controlemedicamentos.Cenario.sp;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tomei, Pulei, Desfazer, dose não marcada, compra e correção de estoque viram eventos. */
@IntegracaoTest
@AutoConfigureMockMvc
@Transactional
class EventosDoseEEstoqueIT {

    @Autowired MockMvc mvc;
    @Autowired Cenario cenario;
    @Autowired TokenService tokens;
    @Autowired RelogioDeTeste relogio;
    @Autowired DoseRepository doses;
    @Autowired AvisosDoseService avisos;

    Paciente maria;
    Medicamento losartana;
    Dose dose;
    String token;

    @BeforeEach
    void setUp() {
        Usuario felipe = cenario.usuario("Felipe", "felipe@exemplo.com");
        maria = cenario.paciente("Dona Maria", felipe);
        token = tokens.gerar(felipe).accessToken();
        losartana = cenario.medicamento(maria, "Losartana");
        cenario.estoque(losartana, 10, felipe);
        Posologia receita = cenario.horarios(losartana, LocalDate.of(2026, 12, 1), LocalTime.of(8, 0));
        dose = doses.save(new Dose(receita, sp(2026, 12, 21, 8, 0)));
        relogio.definir(sp(2026, 12, 21, 8, 5));
    }

    @AfterEach
    void tearDown() {
        relogio.voltarAoNormal();
    }

    @Test
    void tomarEDesfazerFicamNoHistorico() throws Exception {
        chamar(post("/api/doses/{id}/tomar", dose.getId()), "{}").andExpect(status().isOk());
        relogio.definir(sp(2026, 12, 21, 8, 10));
        chamar(post("/api/doses/{id}/desfazer", dose.getId()), "{}").andExpect(status().isOk());

        historico()
                .andExpect(jsonPath("$.eventos[0].frase").value("Felipe desfez a marcação de Losartana das 08:00"))
                .andExpect(jsonPath("$.eventos[1].frase").value("Felipe marcou Tomei: Losartana (1 comprimido)"));
    }

    @Test
    void tomeiEmOutroHorarioMostraAHora() throws Exception {
        chamar(post("/api/doses/{id}/tomar", dose.getId()), "{\"tomadaEm\": \"2026-12-21T07:35:00-03:00\"}")
                .andExpect(status().isOk());

        historico().andExpect(jsonPath("$.eventos[0].frase")
                .value("Felipe marcou Tomei: Losartana (1 comprimido), tomou às 07:35"));
    }

    @Test
    void puleiGuardaOMotivo() throws Exception {
        chamar(post("/api/doses/{id}/pular", dose.getId()), "{\"motivo\": \"Pressão baixa\"}").andExpect(status().isOk());

        historico().andExpect(jsonPath("$.eventos[0].frase")
                .value("Felipe marcou Pulei: Losartana das 08:00 (\"Pressão baixa\")"));
    }

    @Test
    void perdidaPeloJobViraEvento() throws Exception {
        relogio.definir(sp(2026, 12, 21, 9, 0));
        avisos.registrarPerdida(dose.getId());

        historico().andExpect(jsonPath("$.eventos[0].frase").value("Dose das 08:00 de Losartana não foi marcada"));
    }

    @Test
    void compreiEAjusteViramEvento() throws Exception {
        chamar(post("/api/medicamentos/{id}/estoque/entradas", losartana.getId()), "{\"quantidade\": 30}")
                .andExpect(status().isOk());
        relogio.definir(sp(2026, 12, 21, 8, 6));
        chamar(post("/api/medicamentos/{id}/estoque/ajustes", losartana.getId()),
                "{\"quantidade\": -28, \"motivo\": \"Contei a caixa\"}").andExpect(status().isOk());

        historico()
                .andExpect(jsonPath("$.eventos", hasSize(2)))
                .andExpect(jsonPath("$.eventos[0].frase").value("Felipe corrigiu o estoque de Losartana para 12 comprimidos"))
                .andExpect(jsonPath("$.eventos[1].frase").value("Felipe comprou 30 comprimidos de Losartana"));
    }

    private ResultActions historico() throws Exception {
        return mvc.perform(get("/api/pacientes/{id}/historico", maria.getId()).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    private ResultActions chamar(MockHttpServletRequestBuilder req, String corpo) throws Exception {
        return mvc.perform(req.header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }
}
