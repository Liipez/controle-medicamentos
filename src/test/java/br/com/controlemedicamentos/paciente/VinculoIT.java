package br.com.controlemedicamentos.paciente;

import br.com.controlemedicamentos.Cenario;
import br.com.controlemedicamentos.IntegracaoTest;
import br.com.controlemedicamentos.auth.TokenService;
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

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Felipe é responsável pela Dona Maria e convida a Ana (filha) para ajudar. */
@IntegracaoTest
@AutoConfigureMockMvc
@Transactional
class VinculoIT {

    static final String CONVITE_ANA = """
            {"email": "ana@exemplo.com", "papel": "FAMILIAR",
             "podeEditar": false, "podeRegistrarDose": true, "recebeAlertas": true}
            """;

    @Autowired MockMvc mvc;
    @Autowired Cenario cenario;
    @Autowired TokenService tokens;

    Paciente maria;
    String tokenFelipe, tokenAna, tokenEstranho;

    @BeforeEach
    void setUp() {
        Usuario felipe = cenario.usuario("Felipe", "felipe@exemplo.com");
        Usuario ana = cenario.usuario("Ana", "ana@exemplo.com");
        maria = cenario.paciente("Dona Maria", felipe);
        tokenFelipe = tokens.gerar(felipe).accessToken();
        tokenAna = tokens.gerar(ana).accessToken();
        tokenEstranho = tokens.gerar(cenario.usuario("Estranho", "estranho@exemplo.com")).accessToken();
    }

    // ---- fluxo feliz ---------------------------------------------------------------

    @Test
    void convidarEAceitar() throws Exception {
        String id = idDe(convidar(tokenFelipe, CONVITE_ANA)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Ana"))
                .andExpect(jsonPath("$.papel").value("FAMILIAR"))
                .andExpect(jsonPath("$.status").value("PENDENTE"))
                .andExpect(jsonPath("$.podeRegistrarDose").value(true))
                .andExpect(jsonPath("$.convidadoPor").value("Felipe")));

        // Antes de aceitar, a Ana ainda não enxerga a paciente
        chamar(get("/api/pacientes"), tokenAna).andExpect(jsonPath("$", hasSize(0)));
        chamar(get("/api/convites"), tokenAna)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].paciente").value("Dona Maria"));

        chamar(post("/api/convites/{id}/aceitar", id), tokenAna)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ATIVO"));

        chamar(get("/api/pacientes"), tokenAna).andExpect(jsonPath("$[0].nome").value("Dona Maria"));
        chamar(get("/api/convites"), tokenAna).andExpect(jsonPath("$", hasSize(0)));
        chamar(get("/api/pacientes/{id}/vinculos", maria.getId()), tokenAna)
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].papel").value("RESPONSAVEL"));
    }

    @Test
    void recusarEDepoisSerConvidadoDeNovo() throws Exception {
        String id = idDe(convidar(tokenFelipe, CONVITE_ANA));

        chamar(post("/api/convites/{id}/recusar", id), tokenAna).andExpect(status().isNoContent());
        chamar(get("/api/convites"), tokenAna).andExpect(jsonPath("$", hasSize(0)));
        chamar(get("/api/pacientes/{id}/vinculos", maria.getId()), tokenFelipe).andExpect(jsonPath("$", hasSize(1)));

        convidar(tokenFelipe, CONVITE_ANA).andExpect(status().isCreated());
    }

    @Test
    void emailComMaiusculasEEspacosTambemAcha() throws Exception {
        convidar(tokenFelipe, CONVITE_ANA.replace("ana@exemplo.com", "  ANA@Exemplo.com "))
                .andExpect(status().isCreated());
    }

    // ---- erros ---------------------------------------------------------------------

    // ---- convite para quem ainda não tem conta ---------------------------------------

    static final String CONVITE_NOVA = CONVITE_ANA.replace("ana@exemplo.com", "nova@exemplo.com");

    @Test
    void convidarEmailSemContaGuardaOConvite() throws Exception {
        convidar(tokenFelipe, CONVITE_NOVA)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.semConta").value(true))
                .andExpect(jsonPath("$.email").value("nova@exemplo.com"))
                .andExpect(jsonPath("$.nome").doesNotExist())
                .andExpect(jsonPath("$.usuarioId").doesNotExist())
                .andExpect(jsonPath("$.status").value("PENDENTE"));

        chamar(get("/api/pacientes/{id}/vinculos", maria.getId()), tokenFelipe)
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[1].email").value("nova@exemplo.com"))
                .andExpect(jsonPath("$[1].semConta").value(true));
    }

    @Test
    void quemSeCadastraComOEmailVeOConviteEAceita() throws Exception {
        convidar(tokenFelipe, CONVITE_NOVA).andExpect(status().isCreated());

        String tokenNova = JsonPath.read(mvc.perform(post("/api/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nome": "Nova", "email": "  NOVA@Exemplo.com ", "senha": "senha-de-teste",
                         "aceitouTermosDeUso": true, "aceitouTratamentoDadosSaude": true}
                        """)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(),
                "$.accessToken");

        String convite = JsonPath.read(chamar(get("/api/convites"), tokenNova)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].paciente").value("Dona Maria"))
                .andExpect(jsonPath("$[0].semConta").value(false))
                .andExpect(jsonPath("$[0].nome").value("Nova"))
                .andReturn().getResponse().getContentAsString(), "$[0].id");

        chamar(post("/api/convites/{id}/aceitar", convite), tokenNova).andExpect(status().isOk());
        chamar(get("/api/pacientes"), tokenNova).andExpect(jsonPath("$[0].nome").value("Dona Maria"));
    }

    @Test
    void convidarDuasVezesOMesmoEmailSemContaRetorna409() throws Exception {
        convidar(tokenFelipe, CONVITE_NOVA).andExpect(status().isCreated());
        convidar(tokenFelipe, CONVITE_NOVA.replace("nova@", "NOVA@"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Esta pessoa já tem um convite esperando resposta"));
    }

    @Test
    void responsavelCancelaConviteSemConta() throws Exception {
        String id = idDe(convidar(tokenFelipe, CONVITE_NOVA));

        chamar(delete("/api/vinculos/{id}", id), tokenFelipe).andExpect(status().isNoContent());
        chamar(get("/api/pacientes/{id}/vinculos", maria.getId()), tokenFelipe).andExpect(jsonPath("$", hasSize(1)));
        convidar(tokenFelipe, CONVITE_NOVA).andExpect(status().isCreated());
    }

    @Test
    void conviteCanceladoNaoApareceParaQuemSeCadastraDepois() throws Exception {
        String id = idDe(convidar(tokenFelipe, CONVITE_NOVA));
        chamar(delete("/api/vinculos/{id}", id), tokenFelipe).andExpect(status().isNoContent());

        String tokenNova = JsonPath.read(mvc.perform(post("/api/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nome": "Nova", "email": "nova@exemplo.com", "senha": "senha-de-teste",
                         "aceitouTermosDeUso": true, "aceitouTratamentoDadosSaude": true}
                        """)).andReturn().getResponse().getContentAsString(), "$.accessToken");
        chamar(get("/api/convites"), tokenNova).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void conviteRepetidoOuQuemJaCuidaDa409() throws Exception {
        String id = idDe(convidar(tokenFelipe, CONVITE_ANA));
        convidar(tokenFelipe, CONVITE_ANA).andExpect(status().isConflict());

        aceitar(id);
        convidar(tokenFelipe, CONVITE_ANA)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Esta pessoa já ajuda a cuidar do paciente"));
    }

    @Test
    void papelOuConvidadoInvalidos() throws Exception {
        convidar(tokenFelipe, CONVITE_ANA.replace("FAMILIAR", "RESPONSAVEL")).andExpect(status().isUnprocessableEntity());
        convidar(tokenFelipe, CONVITE_ANA.replace("ana@", "felipe@")).andExpect(status().isUnprocessableEntity());
        convidar(tokenFelipe, CONVITE_ANA.replace("ana@exemplo.com", "nao-e-email")).andExpect(status().isBadRequest());
    }

    @Test
    void soOResponsavelConvida() throws Exception {
        aceitar(idDe(convidar(tokenFelipe, CONVITE_ANA)));

        convidar(tokenAna, CONVITE_ANA.replace("ana@", "estranho@")).andExpect(status().isForbidden());
        convidar(tokenEstranho, CONVITE_ANA).andExpect(status().isNotFound());
    }

    @Test
    void ninguemAceitaConviteDosOutros() throws Exception {
        String id = idDe(convidar(tokenFelipe, CONVITE_ANA));

        chamar(post("/api/convites/{id}/aceitar", id), tokenEstranho).andExpect(status().isNotFound());
        chamar(post("/api/convites/{id}/aceitar", id), tokenFelipe).andExpect(status().isNotFound());
    }

    // ---- permissões e saída --------------------------------------------------------

    @Test
    void responsavelMudaPermissoes() throws Exception {
        String id = idDe(convidar(tokenFelipe, CONVITE_ANA));
        aceitar(id);

        chamar(put("/api/vinculos/{id}/permissoes", id)
                .content("{\"podeEditar\": true, \"podeRegistrarDose\": false, \"recebeAlertas\": false}"), tokenFelipe)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.podeEditar").value(true))
                .andExpect(jsonPath("$.podeRegistrarDose").value(false));

        chamar(put("/api/vinculos/{id}/permissoes", id)
                .content("{\"podeEditar\": true, \"podeRegistrarDose\": true, \"recebeAlertas\": true}"), tokenAna)
                .andExpect(status().isForbidden());
    }

    @Test
    void responsavelRemoveAlguemQuePerdeOAcesso() throws Exception {
        String id = idDe(convidar(tokenFelipe, CONVITE_ANA));
        aceitar(id);

        chamar(delete("/api/vinculos/{id}", id), tokenFelipe).andExpect(status().isNoContent());

        chamar(get("/api/pacientes/{id}", maria.getId()), tokenAna).andExpect(status().isNotFound());
    }

    @Test
    void qualquerUmPodeSairMenosOResponsavel() throws Exception {
        String idAna = idDe(convidar(tokenFelipe, CONVITE_ANA));
        aceitar(idAna);
        chamar(delete("/api/vinculos/{id}", idAna), tokenAna).andExpect(status().isNoContent());

        String idFelipe = JsonPath.read(chamar(get("/api/pacientes/{id}/vinculos", maria.getId()), tokenFelipe)
                .andReturn().getResponse().getContentAsString(), "$[0].id");
        chamar(delete("/api/vinculos/{id}", idFelipe), tokenFelipe).andExpect(status().isUnprocessableEntity());
    }

    // ---- ajudantes -----------------------------------------------------------------

    private ResultActions convidar(String token, String json) throws Exception {
        return chamar(post("/api/pacientes/{id}/convites", maria.getId()).content(json), token);
    }

    private void aceitar(String vinculoId) throws Exception {
        chamar(post("/api/convites/{id}/aceitar", vinculoId), tokenAna).andExpect(status().isOk());
    }

    private ResultActions chamar(MockHttpServletRequestBuilder req, String token) throws Exception {
        return mvc.perform(req.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON));
    }

    private static String idDe(ResultActions r) throws Exception {
        return JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.id");
    }
}
