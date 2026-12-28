package br.com.controlemedicamentos.medicamento;

import br.com.controlemedicamentos.Cenario;
import br.com.controlemedicamentos.IntegracaoTest;
import br.com.controlemedicamentos.auth.TokenService;
import br.com.controlemedicamentos.dose.Dose;
import br.com.controlemedicamentos.dose.DoseRepository;
import br.com.controlemedicamentos.dose.StatusDose;
import br.com.controlemedicamentos.paciente.Paciente;
import br.com.controlemedicamentos.paciente.PapelVinculo;
import br.com.controlemedicamentos.posologia.Posologia;
import br.com.controlemedicamentos.posologia.PosologiaRepository;
import br.com.controlemedicamentos.usuario.Usuario;
import com.jayway.jsonpath.JsonPath;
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
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Felipe é responsável pela Dona Maria; Ana é familiar dela, só pode ver. */
@IntegracaoTest
@AutoConfigureMockMvc
@Transactional
class MedicamentoIT {

    static final String LOSARTANA = """
            {"nome": "Losartana", "unidade": "COMPRIMIDO", "concentracao": "50mg",
             "instrucoes": "Tomar em jejum", "estoqueInicial": 30}
            """;

    @Autowired MockMvc mvc;
    @Autowired Cenario cenario;
    @Autowired TokenService tokens;
    @Autowired DoseRepository doses;
    @Autowired PosologiaRepository posologias;

    Usuario felipe, ana;
    Paciente maria;
    String tokenFelipe, tokenAna, tokenEstranho;

    @BeforeEach
    void setUp() {
        felipe = cenario.usuario("Felipe", "felipe@exemplo.com");
        ana = cenario.usuario("Ana", "ana@exemplo.com");
        maria = cenario.paciente("Dona Maria", felipe);
        cenario.vinculo(ana, maria, PapelVinculo.FAMILIAR, false, true);
        tokenFelipe = tokens.gerar(felipe).accessToken();
        tokenAna = tokens.gerar(ana).accessToken();
        tokenEstranho = tokens.gerar(cenario.usuario("Estranho", "estranho@exemplo.com")).accessToken();
    }

    // ---- cadastro e listagem -------------------------------------------------------

    @Test
    void cadastrarComEstoqueInicialJaRegistraAEntrada() throws Exception {
        String id = idDe(criar(tokenFelipe, LOSARTANA)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Losartana"))
                .andExpect(jsonPath("$.unidade").value("COMPRIMIDO"))
                .andExpect(jsonPath("$.estoque").value(30))
                .andExpect(jsonPath("$.ativo").value(true)));

        chamar(get("/api/medicamentos/{id}/estoque", id), tokenFelipe)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidade").value(30))
                .andExpect(jsonPath("$.historico", hasSize(1)))
                .andExpect(jsonPath("$.historico[0].tipo").value("ENTRADA"))
                .andExpect(jsonPath("$.historico[0].observacao").value("Estoque inicial"))
                .andExpect(jsonPath("$.historico[0].registradaPor").value("Felipe"));
    }

    @Test
    void semEstoqueInicialComecaEmZero() throws Exception {
        criar(tokenFelipe, """
                {"nome": "Dipirona", "unidade": "GOTA"}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estoque").value(0))
                .andExpect(jsonPath("$.diasRestantes").doesNotExist());   // sem receita, não dá para prever
    }

    @Test
    void dadosInvalidosRetornam400() throws Exception {
        criar(tokenFelipe, """
                {"nome": "", "unidade": "BALDE"}
                """)
                .andExpect(status().isBadRequest());
        criar(tokenFelipe, """
                {"nome": "Losartana", "estoqueInicial": -1}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.unidade").exists())
                .andExpect(jsonPath("$.campos.estoqueInicial").exists());
    }

    @Test
    void listaMostraQuantosDiasAindaDa() throws Exception {
        String id = idDe(criar(tokenFelipe, """
                {"nome": "Losartana", "unidade": "COMPRIMIDO", "estoqueInicial": 10}
                """));
        // 1 comprimido às 8h e às 20h = 2 por dia; 10 comprimidos dão 5 dias (= dias para aviso)
        cenario.horarios(medicamento(id), LocalDate.now(Cenario.SP).minusDays(1), LocalTime.of(8, 0), LocalTime.of(20, 0));

        chamar(get("/api/pacientes/{id}/medicamentos", maria.getId()), tokenAna)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].diasRestantes").value(5))
                .andExpect(jsonPath("$[0].estoqueBaixo").value(true));
    }

    // ---- quem pode o quê ---------------------------------------------------------

    @Test
    void familiarSemPermissaoDeEdicaoNaoCadastraNemMexeNoEstoque() throws Exception {
        criar(tokenAna, LOSARTANA).andExpect(status().isForbidden());

        String id = idDe(criar(tokenFelipe, LOSARTANA));
        chamar(post("/api/medicamentos/{id}/estoque/entradas", id).content("{\"quantidade\": 10}"), tokenAna)
                .andExpect(status().isForbidden());
        chamar(get("/api/medicamentos/{id}/estoque", id), tokenAna).andExpect(status().isOk());
    }

    @Test
    void quemNaoTemVinculoRecebe404() throws Exception {
        criar(tokenEstranho, LOSARTANA).andExpect(status().isNotFound());
        chamar(get("/api/pacientes/{id}/medicamentos", maria.getId()), tokenEstranho).andExpect(status().isNotFound());

        String id = idDe(criar(tokenFelipe, LOSARTANA));
        chamar(get("/api/medicamentos/{id}", id), tokenEstranho)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Medicamento não encontrado"));
        chamar(post("/api/medicamentos/{id}/estoque/entradas", id).content("{\"quantidade\": 10}"), tokenEstranho)
                .andExpect(status().isNotFound());
    }

    // ---- estoque -------------------------------------------------------------------

    @Test
    void entradaEAjusteMudamOSaldoEFicamNoHistorico() throws Exception {
        String id = idDe(criar(tokenFelipe, LOSARTANA));

        chamar(post("/api/medicamentos/{id}/estoque/entradas", id)
                .content("{\"quantidade\": 15, \"observacao\": \"Caixa do posto\"}"), tokenFelipe)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidade").value(45));

        chamar(post("/api/medicamentos/{id}/estoque/ajustes", id)
                .content("{\"quantidade\": -2, \"motivo\": \"Caiu no chão\"}"), tokenFelipe)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidade").value(43))
                .andExpect(jsonPath("$.historico", hasSize(3)));
    }

    @Test
    void estoqueNuncaFicaNegativo() throws Exception {
        String id = idDe(criar(tokenFelipe, LOSARTANA));

        chamar(post("/api/medicamentos/{id}/estoque/ajustes", id)
                .content("{\"quantidade\": -31, \"motivo\": \"Contagem\"}"), tokenFelipe)
                .andExpect(status().isUnprocessableEntity());
        chamar(post("/api/medicamentos/{id}/estoque/ajustes", id)
                .content("{\"quantidade\": -1}"), tokenFelipe)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.motivo").exists());
        chamar(post("/api/medicamentos/{id}/estoque/entradas", id)
                .content("{\"quantidade\": 0}"), tokenFelipe)
                .andExpect(status().isBadRequest());
    }

    @Test
    void alterarDiasParaAviso() throws Exception {
        String id = idDe(criar(tokenFelipe, LOSARTANA));

        chamar(put("/api/medicamentos/{id}/estoque/aviso", id).content("{\"diasParaAviso\": 10}"), tokenFelipe)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diasParaAviso").value(10));
        chamar(put("/api/medicamentos/{id}/estoque/aviso", id).content("{\"diasParaAviso\": 0}"), tokenFelipe)
                .andExpect(status().isBadRequest());
    }

    // ---- desativar -----------------------------------------------------------------

    @Test
    void desativarEncerraAsReceitasApagaDosesFuturasEMantemOHistorico() throws Exception {
        String id = idDe(criar(tokenFelipe, LOSARTANA));
        Posologia receita = cenario.horarios(medicamento(id), LocalDate.now(Cenario.SP).minusDays(2), LocalTime.of(8, 0));
        Instant agora = Instant.now();
        Dose passada = doses.save(new Dose(receita, agora.minus(Duration.ofDays(1))));
        passada.marcarTomada(felipe, agora.minus(Duration.ofDays(1)), agora);
        doses.save(new Dose(receita, agora.plus(Duration.ofDays(1))));

        chamar(post("/api/medicamentos/{id}/desativar", id), tokenFelipe)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(false));

        assertThat(posologias.findById(receita.getId()).orElseThrow().isAtiva()).isFalse();
        assertThat(doses.findTodasDoPaciente(maria.getId())).extracting(Dose::getStatus)
                .containsExactly(StatusDose.TOMADA);

        chamar(get("/api/pacientes/{id}/medicamentos", maria.getId()), tokenFelipe)
                .andExpect(jsonPath("$", hasSize(0)));
        chamar(get("/api/pacientes/{id}/medicamentos", maria.getId()).param("incluirInativos", "true"), tokenFelipe)
                .andExpect(jsonPath("$", hasSize(1)));
        chamar(post("/api/medicamentos/{id}/estoque/entradas", id).content("{\"quantidade\": 5}"), tokenFelipe)
                .andExpect(status().isUnprocessableEntity());
        chamar(post("/api/medicamentos/{id}/desativar", id), tokenFelipe)
                .andExpect(status().isUnprocessableEntity());
    }

    // ---- ajudantes -----------------------------------------------------------------

    // ---- editar e voltar a tomar ----------------------------------------------------

    static final String LOSARTANA_EDITADA = """
            {"nome": "Losartana potássica", "unidade": "CAPSULA", "concentracao": "100mg",
             "instrucoes": "Depois do café", "principioAtivo": "losartana", "formaFarmaceutica": "cápsula"}
            """;

    @Test
    void editarMedicamentoMudaOsDetalhes() throws Exception {
        String id = idDe(criar(tokenFelipe, LOSARTANA));

        chamar(put("/api/medicamentos/{id}", id).content(LOSARTANA_EDITADA), tokenFelipe)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Losartana potássica"))
                .andExpect(jsonPath("$.unidade").value("CAPSULA"))
                .andExpect(jsonPath("$.concentracao").value("100mg"))
                .andExpect(jsonPath("$.instrucoes").value("Depois do café"));
    }

    @Test
    void editarUnidadeNaoMexeNaQuantidadeDoEstoque() throws Exception {
        String id = idDe(criar(tokenFelipe, LOSARTANA));

        chamar(put("/api/medicamentos/{id}", id).content(LOSARTANA_EDITADA), tokenFelipe)
                .andExpect(jsonPath("$.estoque").value(30));
    }

    @Test
    void editarComNomeVazioRetorna400() throws Exception {
        String id = idDe(criar(tokenFelipe, LOSARTANA));
        chamar(put("/api/medicamentos/{id}", id).content("{\"nome\": \" \", \"unidade\": \"COMPRIMIDO\"}"),
                tokenFelipe).andExpect(status().isBadRequest());
    }

    @Test
    void editarSemPermissaoRetorna403() throws Exception {
        String id = idDe(criar(tokenFelipe, LOSARTANA));
        chamar(put("/api/medicamentos/{id}", id).content(LOSARTANA_EDITADA), tokenAna)
                .andExpect(status().isForbidden());
    }

    @Test
    void reativarMedicamentoParadoVoltaParaALista() throws Exception {
        String id = idDe(criar(tokenFelipe, LOSARTANA));
        chamar(post("/api/medicamentos/{id}/posologias", id)
                .content("{\"tipo\": \"HORARIOS_FIXOS\", \"quantidadePorDose\": 1, \"horarios\": [\"08:00\"]}"),
                tokenFelipe).andExpect(status().isCreated());
        chamar(post("/api/medicamentos/{id}/desativar", id), tokenFelipe).andExpect(status().isOk());

        chamar(post("/api/medicamentos/{id}/reativar", id), tokenFelipe)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(true));

        chamar(get("/api/pacientes/{id}/medicamentos", maria.getId()), tokenFelipe)
                .andExpect(jsonPath("$", hasSize(1)));
        chamar(get("/api/medicamentos/{id}/posologias", id), tokenFelipe)
                .andExpect(jsonPath("$[0].ativa").value(false));
    }

    @Test
    void reativarMedicamentoAtivoRetorna422() throws Exception {
        String id = idDe(criar(tokenFelipe, LOSARTANA));
        chamar(post("/api/medicamentos/{id}/reativar", id), tokenFelipe)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("Este medicamento já está em uso"));
    }

    @Test
    void reativarSemPermissaoRetorna403() throws Exception {
        String id = idDe(criar(tokenFelipe, LOSARTANA));
        chamar(post("/api/medicamentos/{id}/desativar", id), tokenFelipe);
        chamar(post("/api/medicamentos/{id}/reativar", id), tokenAna).andExpect(status().isForbidden());
    }

    private ResultActions criar(String token, String json) throws Exception {
        return chamar(post("/api/pacientes/{id}/medicamentos", maria.getId()).content(json), token);
    }

    private ResultActions chamar(MockHttpServletRequestBuilder req, String token) throws Exception {
        return mvc.perform(req.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON));
    }

    private static String idDe(ResultActions r) throws Exception {
        return JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.id");
    }

    @Autowired MedicamentoRepository medicamentos;

    private Medicamento medicamento(String id) {
        return medicamentos.findById(UUID.fromString(id)).orElseThrow();
    }
}
