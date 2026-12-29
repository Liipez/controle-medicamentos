package br.com.controlemedicamentos.historico;

import br.com.controlemedicamentos.Cenario;
import br.com.controlemedicamentos.IntegracaoTest;
import br.com.controlemedicamentos.RelogioDeTeste;
import br.com.controlemedicamentos.auth.TokenService;
import br.com.controlemedicamentos.paciente.Paciente;
import br.com.controlemedicamentos.usuario.Usuario;
import com.jayway.jsonpath.JsonPath;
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

import java.time.Duration;
import java.util.List;

import static br.com.controlemedicamentos.Cenario.sp;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Remédio, receita, pessoas e dados do paciente viram eventos. */
@IntegracaoTest
@AutoConfigureMockMvc
@Transactional
class EventosCadastroIT {

    @Autowired MockMvc mvc;
    @Autowired Cenario cenario;
    @Autowired TokenService tokens;
    @Autowired RelogioDeTeste relogio;

    Paciente maria;
    String felipe, bia, carla;

    @BeforeEach
    void setUp() {
        Usuario f = cenario.usuario("Felipe", "felipe@exemplo.com");
        maria = cenario.paciente("Dona Maria", f);
        felipe = tokens.gerar(f).accessToken();
        // Os tokens saem antes de mexer no relógio: com a data de teste eles já nasceriam vencidos.
        bia = tokens.gerar(cenario.usuario("Bia", "bia@exemplo.com")).accessToken();
        carla = tokens.gerar(cenario.usuario("Carla", "carla@exemplo.com")).accessToken();
        relogio.definir(sp(2026, 12, 21, 8, 0));
    }

    @AfterEach
    void tearDown() {
        relogio.voltarAoNormal();
    }

    @Test
    void remedioCadastradoEditadoParadoEVoltou() throws Exception {
        String rem = novoRemedio("Losartana");
        ok(put("/api/medicamentos/{id}", rem), "{\"nome\": \"Losartana\", \"unidade\": \"COMPRIMIDO\", \"concentracao\": \"100 mg\"}");
        ok(post("/api/medicamentos/{id}/desativar", rem), "{}");
        ok(post("/api/medicamentos/{id}/reativar", rem), "{}");

        assertThat(frases()).containsExactly(
                "Felipe marcou que voltou a tomar Losartana 100 mg",
                "Felipe marcou que parou de tomar Losartana 100 mg",
                "Felipe editou o remédio Losartana 100 mg",
                "Felipe cadastrou o remédio Losartana 50 mg");
    }

    @Test
    void renomearNaoMudaOPassado() throws Exception {
        String rem = novoRemedio("Losartana");
        ok(put("/api/medicamentos/{id}", rem), "{\"nome\": \"Losartana Potássica\", \"unidade\": \"COMPRIMIDO\"}");

        assertThat(frases()).containsExactly(
                "Felipe editou o remédio Losartana Potássica",
                "Felipe cadastrou o remédio Losartana 50 mg");
    }

    @Test
    void receitaCadastradaMudouEEncerrada() throws Exception {
        String rem = novoRemedio("Losartana");
        String receita = id(ok(post("/api/medicamentos/{id}/posologias", rem),
                "{\"tipo\": \"HORARIOS_FIXOS\", \"quantidadePorDose\": 1, \"horarios\": [\"20:00\", \"08:00\"]}"));
        String nova = id(ok(put("/api/posologias/{id}", receita),
                "{\"tipo\": \"INTERVALO\", \"quantidadePorDose\": 1, \"intervaloHoras\": 8, \"horarioInicio\": \"06:00\"}"));
        ok(post("/api/posologias/{id}/encerrar", nova), "{}");

        assertThat(frases()).containsSubsequence(
                "Felipe encerrou a receita de Losartana 50 mg",
                "Felipe mudou a receita de Losartana 50 mg: de 8 em 8 horas",
                "Felipe cadastrou a receita de Losartana 50 mg: 08:00 e 20:00");
    }

    @Test
    void convidarAceitarSairERemover() throws Exception {
        convidar("sem-conta@exemplo.com");
        String conviteBia = convidar("bia@exemplo.com");
        ok(post("/api/convites/{id}/aceitar", conviteBia), "{}", bia);
        chamar(delete("/api/vinculos/{id}", conviteBia), "{}", bia)
                .andExpect(status().isNoContent());
        String conviteCarla = convidar("carla@exemplo.com");
        ok(post("/api/convites/{id}/aceitar", conviteCarla), "{}", carla);
        chamar(delete("/api/vinculos/{id}", conviteCarla), "{}", felipe).andExpect(status().isNoContent());

        assertThat(frases()).containsExactly(
                "Felipe removeu Carla",
                "Carla aceitou o convite e passou a ajudar",
                "Felipe convidou Carla",
                "Bia saiu",
                "Bia aceitou o convite e passou a ajudar",
                "Felipe convidou Bia",
                "Felipe convidou sem-conta@exemplo.com");
    }

    @Test
    void removidoNaoVeMasContinuaNoHistorico() throws Exception {
        String tokenCarla = carla;
        String convite = convidar("carla@exemplo.com");
        ok(post("/api/convites/{id}/aceitar", convite), "{}", tokenCarla);
        chamar(delete("/api/vinculos/{id}", convite), "{}", felipe).andExpect(status().isNoContent());

        mvc.perform(get("/api/pacientes/{id}/historico", maria.getId()).header("Authorization", "Bearer " + tokenCarla))
                .andExpect(status().isNotFound());
        assertThat(frases()).contains("Carla aceitou o convite e passou a ajudar");
    }

    @Test
    void editarPacienteNaoExpoeObservacoes() throws Exception {
        ok(put("/api/pacientes/{id}", maria.getId()), "{\"nome\": \"Dona Maria\", \"observacoes\": \"Alergia a dipirona\"}");

        List<String> frases = frases();
        assertThat(frases).containsExactly("Felipe editou os dados do paciente");
        assertThat(String.join(" ", frases)).doesNotContain("dipirona");
    }

    private String novoRemedio(String nome) throws Exception {
        return id(ok(post("/api/pacientes/{id}/medicamentos", maria.getId()),
                "{\"nome\": \"%s\", \"concentracao\": \"50 mg\", \"unidade\": \"COMPRIMIDO\"}".formatted(nome)));
    }

    private String convidar(String email) throws Exception {
        return id(chamar(post("/api/pacientes/{id}/convites", maria.getId()), """
                {"email": "%s", "papel": "FAMILIAR", "podeEditar": false, "podeRegistrarDose": true, "recebeAlertas": false}
                """.formatted(email), felipe).andExpect(status().isCreated()));
    }

    private List<String> frases() throws Exception {
        String json = mvc.perform(get("/api/pacientes/{id}/historico", maria.getId()).header("Authorization", "Bearer " + felipe))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.eventos[*].frase");
    }

    private ResultActions ok(MockHttpServletRequestBuilder req, String corpo) throws Exception {
        return ok(req, corpo, felipe);
    }

    private ResultActions ok(MockHttpServletRequestBuilder req, String corpo, String token) throws Exception {
        ResultActions r = chamar(req, corpo, token);
        int s = r.andReturn().getResponse().getStatus();
        assertThat(s).as(r.andReturn().getResponse().getContentAsString()).isBetween(200, 299);
        return r;
    }

    /** Cada chamada acontece um minuto depois da anterior, para a ordem do histórico ser certa. */
    private ResultActions chamar(MockHttpServletRequestBuilder req, String corpo, String token) throws Exception {
        relogio.avancar(Duration.ofMinutes(1));
        return mvc.perform(req.header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private static String id(ResultActions r) throws Exception {
        return JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.id");
    }
}
