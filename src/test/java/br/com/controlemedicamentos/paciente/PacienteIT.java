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
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Os mesmos testes que fizemos clicando no Swagger, agora automáticos.
 * Felipe cadastra a Maria. Estranho é outra pessoa, sem vínculo com ela.
 */
@IntegracaoTest
@AutoConfigureMockMvc
@Transactional
class PacienteIT {

    static final String MARIA = """
            {"nome": "Maria da Silva", "dataNascimento": "1945-03-10", "observacoes": "Alergia a dipirona"}
            """;

    static final String PARA_MIM = """
            {"nome": "Felipe", "paraMim": true}
            """;

    @Autowired MockMvc mvc;

    String tokenFelipe;
    String tokenEstranho;

    @BeforeEach
    void cadastrarUsuarios() throws Exception {
        tokenFelipe = cadastrarUsuario("felipe@exemplo.com");
        tokenEstranho = cadastrarUsuario("estranho@exemplo.com");
    }

    @Test
    void cadastrarPacienteRetorna201ComOsDados() throws Exception {
        criarPaciente(tokenFelipe, MARIA)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.nome").value("Maria da Silva"))
                .andExpect(jsonPath("$.dataNascimento").value("1945-03-10"))
                .andExpect(jsonPath("$.observacoes").value("Alergia a dipirona"));
    }

    @Test
    void pacienteCadastradoApareceNaLista() throws Exception {
        criarPaciente(tokenFelipe, MARIA);

        mvc.perform(get("/api/pacientes").header("Authorization", "Bearer " + tokenFelipe))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].nome").value("Maria da Silva"));
    }

    @Test
    void outroUsuarioNaoVeOPacienteNaLista() throws Exception {
        criarPaciente(tokenFelipe, MARIA);

        mvc.perform(get("/api/pacientes").header("Authorization", "Bearer " + tokenEstranho))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void donoConsegueVerODetalhe() throws Exception {
        String id = idDe(criarPaciente(tokenFelipe, MARIA));

        mvc.perform(get("/api/pacientes/{id}", id).header("Authorization", "Bearer " + tokenFelipe))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Maria da Silva"));
    }

    @Test
    void outroUsuarioRecebe404NoDetalhe() throws Exception {
        String id = idDe(criarPaciente(tokenFelipe, MARIA));

        mvc.perform(get("/api/pacientes/{id}", id).header("Authorization", "Bearer " + tokenEstranho))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Paciente não encontrado"));
    }

    @Test
    void nomeVazioRetorna400() throws Exception {
        criarPaciente(tokenFelipe, """
                {"nome": ""}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.nome").exists());
    }

    @Test
    void dataDeNascimentoNoFuturoRetorna400() throws Exception {
        criarPaciente(tokenFelipe, """
                {"nome": "Maria", "dataNascimento": "2999-01-01"}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.dataNascimento").exists());
    }

    @Test
    void semTokenRetorna401() throws Exception {
        mvc.perform(get("/api/pacientes"))
                .andExpect(status().isUnauthorized());
    }

    // ---- editar e excluir -----------------------------------------------------------

    @Test
    void editarPacienteMudaNomeNascimentoEObservacoes() throws Exception {
        String id = idDe(criarPaciente(tokenFelipe, MARIA));

        editar(tokenFelipe, id, """
                {"nome": "Maria Aparecida da Silva", "dataNascimento": "1946-04-11", "observacoes": "Alergia a AAS"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Maria Aparecida da Silva"));

        mvc.perform(get("/api/pacientes/{id}", id).header("Authorization", "Bearer " + tokenFelipe))
                .andExpect(jsonPath("$.nome").value("Maria Aparecida da Silva"))
                .andExpect(jsonPath("$.dataNascimento").value("1946-04-11"))
                .andExpect(jsonPath("$.observacoes").value("Alergia a AAS"));
    }

    @Test
    void editarComNomeVazioRetorna400() throws Exception {
        String id = idDe(criarPaciente(tokenFelipe, MARIA));
        editar(tokenFelipe, id, "{\"nome\": \"\"}").andExpect(status().isBadRequest());
    }

    @Test
    void editarSemPermissaoRetorna403() throws Exception {
        String id = idDe(criarPaciente(tokenFelipe, MARIA));
        String tokenAna = cadastrarUsuario("ana@exemplo.com");
        convidarEAceitar(id, "ana@exemplo.com", tokenAna, false);

        editar(tokenAna, id, MARIA).andExpect(status().isForbidden());
    }

    @Test
    void editarPacienteDeOutroRetorna404() throws Exception {
        String id = idDe(criarPaciente(tokenFelipe, MARIA));
        editar(tokenEstranho, id, MARIA).andExpect(status().isNotFound());
    }

    @Test
    void excluirPacienteApagaTudo() throws Exception {
        String id = idDe(criarPaciente(tokenFelipe, MARIA));
        String remedio = idDe(mvc.perform(post("/api/pacientes/{id}/medicamentos", id)
                .header("Authorization", "Bearer " + tokenFelipe).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\": \"Losartana\", \"unidade\": \"COMPRIMIDO\", \"estoqueInicial\": 10}")));
        mvc.perform(post("/api/medicamentos/{id}/posologias", remedio)
                        .header("Authorization", "Bearer " + tokenFelipe).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\": \"HORARIOS_FIXOS\", \"quantidadePorDose\": 1, \"horarios\": [\"08:00\"]}"))
                .andExpect(status().isCreated());

        mvc.perform(delete("/api/pacientes/{id}", id).header("Authorization", "Bearer " + tokenFelipe))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/pacientes/{id}", id).header("Authorization", "Bearer " + tokenFelipe))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/medicamentos/{id}", remedio).header("Authorization", "Bearer " + tokenFelipe))
                .andExpect(status().isNotFound());
    }

    @Test
    void soOResponsavelExclui() throws Exception {
        String id = idDe(criarPaciente(tokenFelipe, MARIA));
        String tokenAna = cadastrarUsuario("ana@exemplo.com");
        convidarEAceitar(id, "ana@exemplo.com", tokenAna, true);

        mvc.perform(delete("/api/pacientes/{id}", id).header("Authorization", "Bearer " + tokenAna))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Só o responsável pelo paciente pode fazer isso"));
    }

    @Test
    void listaEDetalheMostramMeuPapelEPermissoes() throws Exception {
        String id = idDe(criarPaciente(tokenFelipe, MARIA));
        String tokenAna = cadastrarUsuario("ana@exemplo.com");
        convidarEAceitar(id, "ana@exemplo.com", tokenAna, false);

        mvc.perform(get("/api/pacientes").header("Authorization", "Bearer " + tokenFelipe))
                .andExpect(jsonPath("$[0].meuPapel").value("RESPONSAVEL"))
                .andExpect(jsonPath("$[0].podeEditar").value(true))
                .andExpect(jsonPath("$[0].podeRegistrarDose").value(true));
        mvc.perform(get("/api/pacientes/{id}", id).header("Authorization", "Bearer " + tokenAna))
                .andExpect(jsonPath("$.meuPapel").value("FAMILIAR"))
                .andExpect(jsonPath("$.podeEditar").value(false));
    }

    @Test
    void criarParaMimMarcaSouEu() throws Exception {
        criarPaciente(tokenFelipe, PARA_MIM)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.souEu").value(true))
                .andExpect(jsonPath("$.temAcessoProprio").value(true))
                .andExpect(jsonPath("$.meuPapel").value("RESPONSAVEL"))
                .andExpect(jsonPath("$.podeEditar").value(true));
    }

    @Test
    void criarSemParaMimNaoEhEu() throws Exception {
        criarPaciente(tokenFelipe, MARIA)
                .andExpect(jsonPath("$.souEu").value(false))
                .andExpect(jsonPath("$.temAcessoProprio").value(false));
    }

    @Test
    void segundoParaMimRetorna409() throws Exception {
        criarPaciente(tokenFelipe, PARA_MIM).andExpect(status().isCreated());
        criarPaciente(tokenFelipe, PARA_MIM)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Você já tem o seu próprio cadastro de remédios"));
    }

    @Test
    void familiarVeSouEuFalso() throws Exception {
        String id = idDe(criarPaciente(tokenFelipe, PARA_MIM));
        String tokenAna = cadastrarUsuario("ana@exemplo.com");
        convidarEAceitar(id, "ana@exemplo.com", tokenAna, false);

        mvc.perform(get("/api/pacientes/{id}", id).header("Authorization", "Bearer " + tokenAna))
                .andExpect(jsonPath("$.souEu").value(false))
                .andExpect(jsonPath("$.temAcessoProprio").value(true));
    }

    // ---- ajudantes: fazem o que você fazia clicando no Swagger -------------------

    private ResultActions editar(String token, String id, String json) throws Exception {
        return mvc.perform(put("/api/pacientes/{id}", id)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    /** O Felipe convida como FAMILIAR e a pessoa aceita. */
    private void convidarEAceitar(String pacienteId, String email, String tokenConvidado, boolean podeEditar)
            throws Exception {
        String convite = idDe(mvc.perform(post("/api/pacientes/{id}/convites", pacienteId)
                .header("Authorization", "Bearer " + tokenFelipe).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "papel": "FAMILIAR", "podeEditar": %s,
                         "podeRegistrarDose": true, "recebeAlertas": true}
                        """.formatted(email, podeEditar))));
        mvc.perform(post("/api/convites/{id}/aceitar", convite).header("Authorization", "Bearer " + tokenConvidado))
                .andExpect(status().isOk());
    }

    /** Cadastra uma conta e devolve o token (o "crachá"). */
    private String cadastrarUsuario(String email) throws Exception {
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

    private ResultActions criarPaciente(String token, String json) throws Exception {
        return mvc.perform(post("/api/pacientes")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private String idDe(ResultActions resultado) throws Exception {
        return JsonPath.read(resultado.andReturn().getResponse().getContentAsString(), "$.id");
    }
}