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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

    // ---- ajudantes: fazem o que você fazia clicando no Swagger -------------------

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