package br.com.controlemedicamentos.paciente;

import br.com.controlemedicamentos.IntegracaoTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** O próprio paciente usando o app: convite, aceite, saída e conta excluída. */
@IntegracaoTest
@AutoConfigureMockMvc
@Transactional
class ProprioPacienteIT {

    @Autowired MockMvc mvc;

    String tokenFelipe;
    String tokenMaria;
    String pacienteId;

    @BeforeEach
    void setUp() throws Exception {
        tokenFelipe = cadastrar("felipe@exemplo.com");
        tokenMaria = cadastrar("maria@exemplo.com");
        pacienteId = idDe(mvc.perform(post("/api/pacientes").header("Authorization", "Bearer " + tokenFelipe)
                .contentType(MediaType.APPLICATION_JSON).content("{\"nome\": \"Dona Maria\"}")));
    }

    @Test
    void convidarEAceitarLigaAConta() throws Exception {
        aceitar(tokenMaria, idDe(convidar("maria@exemplo.com").andExpect(status().isCreated())));

        paciente(tokenMaria)
                .andExpect(jsonPath("$.souEu").value(true))
                .andExpect(jsonPath("$.meuPapel").value("PROPRIO_PACIENTE"))
                .andExpect(jsonPath("$.podeEditar").value(false))
                .andExpect(jsonPath("$.podeRegistrarDose").value(true));
        paciente(tokenFelipe)
                .andExpect(jsonPath("$.souEu").value(false))
                .andExpect(jsonPath("$.temAcessoProprio").value(true));
    }

    @Test
    void segundoConviteRetorna409() throws Exception {
        convidar("maria@exemplo.com").andExpect(status().isCreated());
        convidar("outra@exemplo.com")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("O próprio paciente já foi convidado"));
    }

    @Test
    void pacienteJaLigadoRetorna409() throws Exception {
        String meu = idDe(mvc.perform(post("/api/pacientes").header("Authorization", "Bearer " + tokenFelipe)
                .contentType(MediaType.APPLICATION_JSON).content("{\"nome\": \"Felipe\", \"paraMim\": true}")));

        convidarPara(meu, "maria@exemplo.com")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Este paciente já tem acesso próprio"));
    }

    @Test
    void contaQueJaEhProprioPacienteNaoAceita() throws Exception {
        mvc.perform(post("/api/pacientes").header("Authorization", "Bearer " + tokenMaria)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nome\": \"Maria\", \"paraMim\": true}"))
                .andExpect(status().isCreated());
        String convite = idDe(convidar("maria@exemplo.com"));

        mvc.perform(post("/api/convites/{id}/aceitar", convite).header("Authorization", "Bearer " + tokenMaria))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Você já tem o seu próprio cadastro de remédios"));
        mvc.perform(get("/api/convites").header("Authorization", "Bearer " + tokenMaria))
                .andExpect(jsonPath("$[0].id").value(convite))
                .andExpect(jsonPath("$[0].status").value("PENDENTE"));
    }

    @Test
    void sairDesligaAContaEPermiteConvidarDeNovo() throws Exception {
        String vinculo = idDe(convidar("maria@exemplo.com"));
        aceitar(tokenMaria, vinculo);

        mvc.perform(delete("/api/vinculos/{id}", vinculo).header("Authorization", "Bearer " + tokenMaria))
                .andExpect(status().isNoContent());

        paciente(tokenFelipe).andExpect(jsonPath("$.temAcessoProprio").value(false));
        convidar("maria@exemplo.com").andExpect(status().isCreated());
    }

    @Test
    void responsavelTiraOProprioPacienteEDesliga() throws Exception {
        String vinculo = idDe(convidar("maria@exemplo.com"));
        aceitar(tokenMaria, vinculo);

        mvc.perform(delete("/api/vinculos/{id}", vinculo).header("Authorization", "Bearer " + tokenFelipe))
                .andExpect(status().isNoContent());

        paciente(tokenFelipe).andExpect(jsonPath("$.temAcessoProprio").value(false));
    }

    @Test
    void excluirAContaDoProprioPacienteMantemOPaciente() throws Exception {
        aceitar(tokenMaria, idDe(convidar("maria@exemplo.com")));

        mvc.perform(delete("/api/usuarios/me").header("Authorization", "Bearer " + tokenMaria)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"senha\": \"senha-de-teste\"}"))
                .andExpect(status().isNoContent());

        paciente(tokenFelipe)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.temAcessoProprio").value(false));
        convidar("outra@exemplo.com").andExpect(status().isCreated());
    }

    @Test
    void conviteSemContaLigaDepoisDoCadastro() throws Exception {
        convidar("nova@exemplo.com").andExpect(status().isCreated());
        String tokenNova = cadastrar("NOVA@exemplo.com");
        String convite = JsonPath.read(mvc.perform(get("/api/convites").header("Authorization", "Bearer " + tokenNova))
                .andReturn().getResponse().getContentAsString(), "$[0].id");

        aceitar(tokenNova, convite);

        paciente(tokenNova).andExpect(jsonPath("$.souEu").value(true));
    }

    // ---- ajudantes ----------------------------------------------------------------

    private ResultActions convidar(String email) throws Exception {
        return convidarPara(pacienteId, email);
    }

    private ResultActions convidarPara(String paciente, String email) throws Exception {
        return mvc.perform(post("/api/pacientes/{id}/convites", paciente)
                .header("Authorization", "Bearer " + tokenFelipe).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "papel": "PROPRIO_PACIENTE", "podeEditar": false,
                         "podeRegistrarDose": true, "recebeAlertas": false}
                        """.formatted(email)));
    }

    private void aceitar(String token, String convite) throws Exception {
        mvc.perform(post("/api/convites/{id}/aceitar", convite).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    private ResultActions paciente(String token) throws Exception {
        return mvc.perform(get("/api/pacientes/{id}", pacienteId).header("Authorization", "Bearer " + token));
    }

    private String cadastrar(String email) throws Exception {
        String resposta = mvc.perform(post("/api/auth/cadastro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "Teste", "email": "%s", "senha": "senha-de-teste",
                                 "aceitouTermosDeUso": true, "aceitouTratamentoDadosSaude": true}
                                """.formatted(email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resposta, "$.accessToken");
    }

    private static String idDe(ResultActions r) throws Exception {
        return JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.id");
    }
}
