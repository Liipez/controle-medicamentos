package br.com.controlemedicamentos.auth;

import br.com.controlemedicamentos.IntegracaoTest;
import br.com.controlemedicamentos.usuario.ConsentimentoRepository;
import br.com.controlemedicamentos.usuario.TipoConsentimento;
import br.com.controlemedicamentos.usuario.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.emptyString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Cadastro e login de ponta a ponta: HTTP → controller → service → banco. */
@IntegracaoTest
@AutoConfigureMockMvc
@Transactional
class AuthIT {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ConsentimentoRepository consentimentos;

    // ---- cadastro ---------------------------------------------------------------

    @Test
    void cadastroCriaContaEDevolveTokenQueJaFunciona() throws Exception {
        String token = tokenDe(cadastrar("Felipe", "felipe@exemplo.com", "senha-forte-123")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(8 * 3600)));

        mvc.perform(get("/api/usuarios/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Felipe"))
                .andExpect(jsonPath("$.email").value("felipe@exemplo.com"))
                .andExpect(jsonPath("$.fusoHorario").value("America/Sao_Paulo"))
                .andExpect(jsonPath("$.senhaHash").doesNotExist());
    }

    @Test
    void senhaEhGuardadaComHashNuncaEmTextoPuro() throws Exception {
        cadastrar("Felipe", "felipe@exemplo.com", "senha-forte-123").andExpect(status().isCreated());

        String hash = usuarios.findByEmail("felipe@exemplo.com").orElseThrow().getSenhaHash();
        assertThat(hash).startsWith("{bcrypt}").doesNotContain("senha-forte-123");
    }

    @Test
    void cadastroRegistraOsDoisConsentimentosComAVersaoDosTermos() throws Exception {
        cadastrar("Felipe", "felipe@exemplo.com", "senha-forte-123").andExpect(status().isCreated());

        var id = usuarios.findByEmail("felipe@exemplo.com").orElseThrow().getId();
        assertThat(consentimentos.findByUsuarioIdAndRevogadoEmIsNull(id))
                .extracting(c -> c.getTipo() + "@" + c.getVersaoTermo())
                .containsExactlyInAnyOrder(
                        TipoConsentimento.TERMOS_DE_USO + "@2026-11",
                        TipoConsentimento.TRATAMENTO_DADOS_SAUDE + "@2026-11");
    }

    @Test
    void emailRepetidoRetorna409MesmoComMaiusculasDiferentes() throws Exception {
        cadastrar("Felipe", "felipe@exemplo.com", "senha-forte-123").andExpect(status().isCreated());

        cadastrar("Outro", "  FELIPE@Exemplo.com ", "outra-senha-123")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Já existe uma conta com este e-mail"));
    }

    @Test
    void dadosInvalidosRetornam400DizendoQualCampoEstaErrado() throws Exception {
        mvc.perform(post("/api/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content("""
                        {"nome": "", "email": "nao-e-email", "senha": "123",
                         "aceitouTermosDeUso": true, "aceitouTratamentoDadosSaude": true}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.campos.nome").exists())
                .andExpect(jsonPath("$.campos.email").exists())
                .andExpect(jsonPath("$.campos.senha").exists());
    }

    @Test
    void semAceitarOsTermosNaoCadastra() throws Exception {
        mvc.perform(post("/api/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content("""
                        {"nome": "Felipe", "email": "felipe@exemplo.com", "senha": "senha-forte-123",
                         "aceitouTermosDeUso": true, "aceitouTratamentoDadosSaude": false}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.aceitouTratamentoDadosSaude")
                        .value("é preciso consentir com o tratamento de dados de saúde"));

        assertThat(usuarios.existsByEmail("felipe@exemplo.com")).isFalse();
    }

    // ---- login ------------------------------------------------------------------

    @Test
    void loginComSenhaCertaDevolveToken() throws Exception {
        cadastrar("Felipe", "felipe@exemplo.com", "senha-forte-123").andExpect(status().isCreated());

        String token = tokenDe(login("Felipe@Exemplo.com", "senha-forte-123")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken", not(emptyString()))));

        mvc.perform(get("/api/usuarios/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("felipe@exemplo.com"));
    }

    @Test
    void senhaErradaEEmailInexistenteDaoAMesmaResposta() throws Exception {
        cadastrar("Felipe", "felipe@exemplo.com", "senha-forte-123").andExpect(status().isCreated());

        // Mesma mensagem nos dois casos: quem tenta adivinhar não descobre quais e-mails têm conta.
        login("felipe@exemplo.com", "senha-errada")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("E-mail ou senha inválidos"));
        login("ninguem@exemplo.com", "qualquer-senha")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("E-mail ou senha inválidos"));
    }

    @Test
    void contaDesativadaNaoConsegueEntrar() throws Exception {
        cadastrar("Felipe", "felipe@exemplo.com", "senha-forte-123").andExpect(status().isCreated());
        usuarios.findByEmail("felipe@exemplo.com").orElseThrow().desativar();

        login("felipe@exemplo.com", "senha-forte-123").andExpect(status().isUnauthorized());
    }

    @Test
    void meSemTokenRetorna401() throws Exception {
        mvc.perform(get("/api/usuarios/me")).andExpect(status().isUnauthorized());
    }

    // ---- utilitários ------------------------------------------------------------

    private ResultActions cadastrar(String nome, String email, String senha) throws Exception {
        return mvc.perform(post("/api/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content("""
                {"nome": "%s", "email": "%s", "senha": "%s",
                 "aceitouTermosDeUso": true, "aceitouTratamentoDadosSaude": true}
                """.formatted(nome, email, senha)));
    }

    private ResultActions login(String email, String senha) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                {"email": "%s", "senha": "%s"}
                """.formatted(email, senha)));
    }

    private static String tokenDe(ResultActions resposta) throws Exception {
        return JsonPath.read(resposta.andReturn().getResponse().getContentAsString(), "$.accessToken");
    }
}
