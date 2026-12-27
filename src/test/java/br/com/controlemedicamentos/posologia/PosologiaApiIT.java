package br.com.controlemedicamentos.posologia;

import br.com.controlemedicamentos.Cenario;
import br.com.controlemedicamentos.IntegracaoTest;
import br.com.controlemedicamentos.RelogioDeTeste;
import br.com.controlemedicamentos.auth.TokenService;
import br.com.controlemedicamentos.dose.Dose;
import br.com.controlemedicamentos.dose.DoseRepository;
import br.com.controlemedicamentos.dose.StatusDose;
import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.paciente.Paciente;
import br.com.controlemedicamentos.paciente.PapelVinculo;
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
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static br.com.controlemedicamentos.Cenario.sp;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Agora: 05/12/2026 às 10:00 em São Paulo. */
@IntegracaoTest
@AutoConfigureMockMvc
@Transactional
class PosologiaApiIT {

    static final String HORARIOS_FIXOS = """
            {"tipo": "HORARIOS_FIXOS", "quantidadePorDose": 1, "horarios": ["08:00", "20:00"]}
            """;

    @Autowired MockMvc mvc;
    @Autowired Cenario cenario;
    @Autowired TokenService tokens;
    @Autowired RelogioDeTeste relogio;
    @Autowired DoseRepository doses;

    Usuario felipe;
    Paciente maria;
    Medicamento losartana;
    String tokenFelipe;

    @BeforeEach
    void setUp() {
        felipe = cenario.usuario("Felipe", "felipe@exemplo.com");
        maria = cenario.paciente("Dona Maria", felipe);
        losartana = cenario.medicamento(maria, "Losartana 50mg");
        // Token gerado com o relógio real (a validade é conferida com o relógio real)
        relogio.voltarAoNormal();
        tokenFelipe = token(felipe);
        relogio.definir(sp(2026, 12, 5, 10, 0));
    }

    @AfterEach
    void tearDown() {
        relogio.voltarAoNormal();
    }

    @Test
    void cadastrarReceitaJaCriaAsDosesNoHorarioDoPaciente() throws Exception {
        criar(tokenFelipe, losartana.getId(), HORARIOS_FIXOS)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("HORARIOS_FIXOS"))
                .andExpect(jsonPath("$.dataInicio").value("2026-12-05"))   // padrão: hoje
                .andExpect(jsonPath("$.toleranciaMinutos").value(30))
                .andExpect(jsonPath("$.ativa").value(true))
                // 08:00 de hoje já passou: a primeira é 20:00 de hoje
                .andExpect(jsonPath("$.proximasDoses[0]").value("2026-12-05T20:00:00-03:00"))
                .andExpect(jsonPath("$.proximasDoses[1]").value("2026-12-06T08:00:00-03:00"));

        assertThat(doses.findByPacienteIdAndAgendadaParaBetweenOrderByAgendadaPara(
                maria.getId(), sp(2026, 12, 1, 0, 0), sp(2026, 12, 31, 0, 0))).hasSize(14);
    }

    @Test
    void receitaDeIntervalo() throws Exception {
        criar(tokenFelipe, losartana.getId(), """
                {"tipo": "INTERVALO", "quantidadePorDose": 0.5, "intervaloHoras": 8,
                 "horarioInicio": "06:00", "dataInicio": "2026-12-05", "dataFim": "2026-12-06"}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.proximasDoses", hasSize(5)))  // 14h e 22h de hoje; 06h, 14h e 22h de amanhã
                .andExpect(jsonPath("$.proximasDoses[0]").value("2026-12-05T14:00:00-03:00"));
    }

    @Test
    void intervaloSemHorarioDeInicioExplicaOQueFalta() throws Exception {
        criar(tokenFelipe, losartana.getId(), """
                {"tipo": "INTERVALO", "quantidadePorDose": 1, "intervaloHoras": 8}
                """)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("Informe intervaloHoras e horarioInicio (ex.: 8 e \"06:00\")"));
    }

    @Test
    void dadosInvalidosRetornam400() throws Exception {
        criar(tokenFelipe, losartana.getId(), """
                {"tipo": "HORARIOS_FIXOS", "quantidadePorDose": 0, "horarios": ["08:00"], "toleranciaMinutos": 1}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.quantidadePorDose").exists())
                .andExpect(jsonPath("$.campos.toleranciaMinutos").exists());
    }

    @Test
    void quemNaoTemVinculoRecebe404ComoSeNaoExistisse() throws Exception {
        String tokenEstranho = tokenDeOutro(cenario.usuario("Estranho", "estranho@exemplo.com"));

        criar(tokenEstranho, losartana.getId(), HORARIOS_FIXOS)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Medicamento não encontrado"));
        mvc.perform(get("/api/medicamentos/{id}/posologias", losartana.getId()).header("Authorization", bearer(tokenEstranho)))
                .andExpect(status().isNotFound());
    }

    @Test
    void familiarSemPermissaoDeEdicaoRecebe403() throws Exception {
        Usuario ana = cenario.usuario("Ana", "ana@exemplo.com");
        cenario.vinculo(ana, maria, PapelVinculo.FAMILIAR, false, true);

        criar(tokenDeOutro(ana), losartana.getId(), HORARIOS_FIXOS)
                .andExpect(status().isForbidden());
    }

    @Test
    void familiarPodeVerAsReceitas() throws Exception {
        Usuario ana = cenario.usuario("Ana", "ana@exemplo.com");
        cenario.vinculo(ana, maria, PapelVinculo.FAMILIAR, false, true);
        criar(tokenFelipe, losartana.getId(), HORARIOS_FIXOS).andExpect(status().isCreated());

        mvc.perform(get("/api/medicamentos/{id}/posologias", losartana.getId()).header("Authorization", bearer(tokenDeOutro(ana))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void encerrarApagaDosesFuturasMasMantemOHistorico() throws Exception {
        String json = criar(tokenFelipe, losartana.getId(), HORARIOS_FIXOS).andReturn().getResponse().getContentAsString();
        UUID posologiaId = UUID.fromString(JsonPath.read(json, "$.id"));

        // Uma dose de ontem foi tomada
        Dose ontem = doses.findById(doses.findTop5ByPosologiaIdAndStatusAndAgendadaParaGreaterThanEqualOrderByAgendadaPara(
                posologiaId, StatusDose.PENDENTE, Instant.EPOCH).getFirst().getId()).orElseThrow();
        relogio.definir(sp(2026, 12, 5, 21, 0));
        ontem.marcarTomada(felipe, sp(2026, 12, 5, 20, 5), sp(2026, 12, 5, 20, 6));

        mvc.perform(post("/api/posologias/{id}/encerrar", posologiaId).header("Authorization", bearer(tokenFelipe)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativa").value(false))
                .andExpect(jsonPath("$.proximasDoses", hasSize(0)));

        List<Dose> restantes = doses.findByPacienteIdAndAgendadaParaBetweenOrderByAgendadaPara(
                maria.getId(), sp(2026, 12, 1, 0, 0), sp(2026, 12, 31, 0, 0));
        assertThat(restantes).extracting(Dose::getStatus).containsExactly(StatusDose.TOMADA);

        mvc.perform(post("/api/posologias/{id}/encerrar", posologiaId).header("Authorization", bearer(tokenFelipe)))
                .andExpect(status().isUnprocessableEntity());
    }

    // ---- editar receita -------------------------------------------------------------

    static final String NOVOS_HORARIOS = """
            {"tipo": "HORARIOS_FIXOS", "quantidadePorDose": 1, "horarios": ["09:00", "21:00"]}
            """;

    @Test
    void editarReceitaEncerraAAntigaECriaANova() throws Exception {
        String antiga = idDe(criar(tokenFelipe, losartana.getId(), HORARIOS_FIXOS));

        String nova = idDe(editar(tokenFelipe, antiga, NOVOS_HORARIOS)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativa").value(true))
                .andExpect(jsonPath("$.horarios", contains("09:00:00", "21:00:00")))
                .andExpect(jsonPath("$.proximasDoses[0]").value("2026-12-05T21:00:00-03:00")));

        assertThat(nova).isNotEqualTo(antiga);
        mvc.perform(get("/api/medicamentos/{id}/posologias", losartana.getId()).header("Authorization", bearer(tokenFelipe)))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(nova))
                .andExpect(jsonPath("$[1].id").value(antiga))
                .andExpect(jsonPath("$[1].ativa").value(false));
    }

    @Test
    void editarDepoisDeTomarADoseDaManhaMantemADoseTomada() throws Exception {
        relogio.definir(sp(2026, 12, 5, 7, 0));
        String antiga = idDe(criar(tokenFelipe, losartana.getId(), HORARIOS_FIXOS));
        relogio.definir(sp(2026, 12, 5, 8, 5));
        String dose08h = JsonPath.read(agendaDeHoje(), "$.doses[0].id");
        mvc.perform(post("/api/doses/{id}/tomar", dose08h).header("Authorization", bearer(tokenFelipe)))
                .andExpect(status().isOk());

        relogio.definir(sp(2026, 12, 5, 10, 0));
        editar(tokenFelipe, antiga, NOVOS_HORARIOS).andExpect(status().isOk());

        String agenda = agendaDeHoje();
        assertThat(JsonPath.<java.util.List<String>>read(agenda, "$.doses[*].horario"))
                .containsExactly("2026-12-05T08:00:00-03:00", "2026-12-05T21:00:00-03:00");
        assertThat(JsonPath.<java.util.List<String>>read(agenda, "$.doses[*].status"))
                .containsExactly("TOMADA", "PENDENTE");
    }

    @Test
    void editarComDataDeInicioNoPassadoComecaHoje() throws Exception {
        String antiga = idDe(criar(tokenFelipe, losartana.getId(), HORARIOS_FIXOS));

        editar(tokenFelipe, antiga, """
                {"tipo": "HORARIOS_FIXOS", "quantidadePorDose": 1, "horarios": ["09:00"], "dataInicio": "2026-11-01"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dataInicio").value("2026-12-05"));
    }

    @Test
    void editarReceitaEncerradaRetorna422() throws Exception {
        String antiga = idDe(criar(tokenFelipe, losartana.getId(), HORARIOS_FIXOS));
        mvc.perform(post("/api/posologias/{id}/encerrar", antiga).header("Authorization", bearer(tokenFelipe)));

        editar(tokenFelipe, antiga, NOVOS_HORARIOS)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("Esta receita já foi encerrada"));
    }

    @Test
    void editarComDadosErradosNaoEncerraAAntiga() throws Exception {
        String antiga = idDe(criar(tokenFelipe, losartana.getId(), HORARIOS_FIXOS));

        editar(tokenFelipe, antiga, """
                {"tipo": "INTERVALO", "quantidadePorDose": 1, "intervaloHoras": 8}
                """).andExpect(status().isUnprocessableEntity());

        mvc.perform(get("/api/medicamentos/{id}/posologias", losartana.getId()).header("Authorization", bearer(tokenFelipe)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].ativa").value(true));
    }

    @Test
    void editarSemPermissaoRetorna403() throws Exception {
        String antiga = idDe(criar(tokenFelipe, losartana.getId(), HORARIOS_FIXOS));
        Usuario ana = cenario.usuario("Ana", "ana@exemplo.com");
        cenario.vinculo(ana, maria, PapelVinculo.FAMILIAR, true, true);

        editar(tokenDeOutro(ana), antiga, NOVOS_HORARIOS).andExpect(status().isForbidden());
    }

    private ResultActions editar(String token, String posologiaId, String corpo) throws Exception {
        return mvc.perform(put("/api/posologias/{id}", posologiaId)
                .header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo));
    }

    private String agendaDeHoje() throws Exception {
        return mvc.perform(get("/api/pacientes/{id}/agenda", maria.getId()).header("Authorization", bearer(tokenFelipe)))
                .andReturn().getResponse().getContentAsString();
    }

    private static String idDe(ResultActions r) throws Exception {
        return JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.id");
    }

    private ResultActions criar(String token, UUID medicamentoId, String corpo) throws Exception {
        return mvc.perform(post("/api/medicamentos/{id}/posologias", medicamentoId)
                .header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo));
    }

    private String tokenDeOutro(Usuario u) {
        Instant congelado = relogio.instant();
        relogio.voltarAoNormal();
        String t = token(u);
        relogio.definir(congelado);
        return t;
    }

    private String token(Usuario u) {
        return tokens.gerar(u).accessToken();
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }
}
