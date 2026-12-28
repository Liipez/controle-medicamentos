package br.com.controlemedicamentos.auth;

import br.com.controlemedicamentos.EnviadorFalso;
import br.com.controlemedicamentos.IntegracaoTest;
import br.com.controlemedicamentos.RelogioDeTeste;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Esqueci minha senha: o link chega por e-mail, vale 1 hora e uma vez só. */
@IntegracaoTest
@AutoConfigureMockMvc
@Transactional
class RecuperacaoSenhaIT {

    private static final Pattern TOKEN = Pattern.compile("token=([A-Za-z0-9_-]+)");

    @Autowired MockMvc mvc;
    @Autowired EnviadorFalso carteiro;
    @Autowired RelogioDeTeste relogio;

    @BeforeEach
    void setUp() throws Exception {
        carteiro.limpar();
        mvc.perform(post("/api/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content("""
                {"nome": "Felipe", "email": "felipe@exemplo.com", "senha": "senha-antiga",
                 "aceitouTermosDeUso": true, "aceitouTratamentoDadosSaude": true}
                """)).andExpect(status().isCreated());
    }

    @AfterEach
    void tearDown() {
        relogio.voltarAoNormal();
        carteiro.limpar();
    }

    @Test
    void pedidoParaEmailCadastradoMandaOLink() throws Exception {
        pedir(" Felipe@Exemplo.com ").andExpect(status().isNoContent());

        assertThat(carteiro.enviados()).hasSize(1);
        assertThat(carteiro.enviados().get(0).para()).isEqualTo("felipe@exemplo.com");
        assertThat(carteiro.enviados().get(0).texto()).contains("http://localhost:4200/redefinir-senha?token=");
    }

    @Test
    void pedidoParaEmailQueNaoExisteTambemDa204ENaoManda() throws Exception {
        pedir("ninguem@exemplo.com").andExpect(status().isNoContent());
        assertThat(carteiro.enviados()).isEmpty();
    }

    @Test
    void redefinirComOLinkTrocaASenha() throws Exception {
        pedir("felipe@exemplo.com");

        redefinir(ultimoToken(), "senha-nova-123").andExpect(status().isNoContent());

        entrar("senha-nova-123").andExpect(status().isOk());
        entrar("senha-antiga").andExpect(status().isUnauthorized());
    }

    @Test
    void linkSoValeUmaVez() throws Exception {
        pedir("felipe@exemplo.com");
        String token = ultimoToken();
        redefinir(token, "senha-nova-123").andExpect(status().isNoContent());

        redefinir(token, "outra-senha-123")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("Este link não vale mais. Peça outro."));
    }

    @Test
    void linkVenceEmUmaHora() throws Exception {
        pedir("felipe@exemplo.com");
        relogio.avancar(Duration.ofMinutes(61));

        redefinir(ultimoToken(), "senha-nova-123").andExpect(status().isUnprocessableEntity());
    }

    @Test
    void pedidoNovoInvalidaOAnterior() throws Exception {
        pedir("felipe@exemplo.com");
        String primeiro = ultimoToken();
        relogio.avancar(Duration.ofMinutes(2));
        pedir("felipe@exemplo.com");

        redefinir(primeiro, "senha-nova-123").andExpect(status().isUnprocessableEntity());
        redefinir(ultimoToken(), "senha-nova-123").andExpect(status().isNoContent());
    }

    @Test
    void pedidosSeguidosMandamUmEmailSo() throws Exception {
        // Sem limite, alguém poderia encher a caixa da pessoa e gastar a cota de e-mails do app
        pedir("felipe@exemplo.com").andExpect(status().isNoContent());
        String primeiro = ultimoToken();
        pedir("felipe@exemplo.com").andExpect(status().isNoContent());
        pedir("felipe@exemplo.com").andExpect(status().isNoContent());

        assertThat(carteiro.enviados()).hasSize(1);
        redefinir(primeiro, "senha-nova-123").andExpect(status().isNoContent());
    }

    @Test
    void tokenInventadoNaoVale() throws Exception {
        redefinir("inventado", "senha-nova-123").andExpect(status().isUnprocessableEntity());
    }

    @Test
    void senhaNovaCurtaRetorna400() throws Exception {
        pedir("felipe@exemplo.com");
        redefinir(ultimoToken(), "curta").andExpect(status().isBadRequest());
    }

    private String ultimoToken() {
        var enviados = carteiro.enviados();
        Matcher m = TOKEN.matcher(enviados.get(enviados.size() - 1).texto());
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    private ResultActions pedir(String email) throws Exception {
        return mvc.perform(post("/api/auth/esqueci-senha").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"%s\"}".formatted(email)));
    }

    private ResultActions redefinir(String token, String senha) throws Exception {
        return mvc.perform(post("/api/auth/redefinir-senha").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\": \"%s\", \"novaSenha\": \"%s\"}".formatted(token, senha)));
    }

    private ResultActions entrar(String senha) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"felipe@exemplo.com\", \"senha\": \"%s\"}".formatted(senha)));
    }
}
