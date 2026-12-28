package br.com.controlemedicamentos.usuario;

import br.com.controlemedicamentos.IntegracaoTest;
import br.com.controlemedicamentos.RelogioDeTeste;
import br.com.controlemedicamentos.auth.TokenService;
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

import java.time.Duration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Minha conta: mudar nome e e-mail, trocar a senha. Felipe tem a senha "senha-de-teste". */
@IntegracaoTest
@AutoConfigureMockMvc
@Transactional
class ContaIT {

    @Autowired MockMvc mvc;
    @Autowired RelogioDeTeste relogio;
    @Autowired UsuarioRepository usuarios;
    @Autowired TokenService tokens;

    String tokenFelipe;

    @BeforeEach
    void setUp() throws Exception {
        tokenFelipe = cadastrar("Felipe", "felipe@exemplo.com");
    }

    @AfterEach
    void tearDown() {
        relogio.voltarAoNormal();
    }

    @Test
    void mudarONomeNaoPedeSenha() throws Exception {
        alterar(tokenFelipe, "{\"nome\": \"Felipe Souza\", \"email\": \"felipe@exemplo.com\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Felipe Souza"))
                .andExpect(jsonPath("$.email").value("felipe@exemplo.com"));
    }

    @Test
    void mudarOEmailPedeASenha() throws Exception {
        alterar(tokenFelipe, "{\"nome\": \"Felipe\", \"email\": \"novo@exemplo.com\"}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Senha incorreta"));

        alterar(tokenFelipe, """
                {"nome": "Felipe", "email": " Novo@Exemplo.com ", "senhaAtual": "senha-de-teste"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("novo@exemplo.com"));

        entrar("novo@exemplo.com", "senha-de-teste").andExpect(status().isOk());
    }

    @Test
    void mudarParaEmailDeOutraContaRetorna409() throws Exception {
        cadastrar("Ana", "ana@exemplo.com");

        alterar(tokenFelipe, """
                {"nome": "Felipe", "email": "ana@exemplo.com", "senhaAtual": "senha-de-teste"}
                """)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Este e-mail já tem conta"));
    }

    @Test
    void nomeVazioRetorna400() throws Exception {
        alterar(tokenFelipe, "{\"nome\": \" \", \"email\": \"felipe@exemplo.com\"}").andExpect(status().isBadRequest());
    }

    @Test
    void trocarSenhaComSenhaAtualErradaRetorna403() throws Exception {
        trocarSenha(tokenFelipe, "errada-123", "nova-senha-123").andExpect(status().isForbidden());
    }

    @Test
    void trocarSenhaCurtaRetorna400() throws Exception {
        trocarSenha(tokenFelipe, "senha-de-teste", "curta").andExpect(status().isBadRequest());
    }

    @Test
    void trocarSenhaDevolveTokenNovoQueFunciona() throws Exception {
        String novo = JsonPath.read(trocarSenha(tokenFelipe, "senha-de-teste", "nova-senha-123")
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.accessToken");

        mvc.perform(get("/api/usuarios/me").header("Authorization", "Bearer " + novo)).andExpect(status().isOk());
        entrar("felipe@exemplo.com", "nova-senha-123").andExpect(status().isOk());
        entrar("felipe@exemplo.com", "senha-de-teste").andExpect(status().isUnauthorized());
    }

    @Test
    void tokenAntigoNaoValeDepoisDeTrocarASenha() throws Exception {
        // Um celular que ficou logado desde antes (token emitido segundos antes da troca)
        relogio.definir(relogio.instant().minus(Duration.ofSeconds(5)));
        String antigo = tokens.gerar(usuarios.findByEmail("felipe@exemplo.com").orElseThrow()).accessToken();
        relogio.voltarAoNormal();

        trocarSenha(tokenFelipe, "senha-de-teste", "nova-senha-123").andExpect(status().isOk());

        mvc.perform(get("/api/usuarios/me").header("Authorization", "Bearer " + antigo))
                .andExpect(status().isUnauthorized());
    }

    private String cadastrar(String nome, String email) throws Exception {
        String r = mvc.perform(post("/api/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content("""
                        {"nome": "%s", "email": "%s", "senha": "senha-de-teste",
                         "aceitouTermosDeUso": true, "aceitouTratamentoDadosSaude": true}
                        """.formatted(nome, email)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(r, "$.accessToken");
    }

    private ResultActions entrar(String email, String senha) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"%s\", \"senha\": \"%s\"}".formatted(email, senha)));
    }

    private ResultActions alterar(String token, String json) throws Exception {
        return mvc.perform(put("/api/usuarios/me").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions trocarSenha(String token, String atual, String nova) throws Exception {
        return mvc.perform(put("/api/usuarios/me/senha").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"senhaAtual\": \"%s\", \"novaSenha\": \"%s\"}".formatted(atual, nova)));
    }
}
