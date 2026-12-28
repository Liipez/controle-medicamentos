package br.com.controlemedicamentos.push;

import br.com.controlemedicamentos.Cenario;
import br.com.controlemedicamentos.IntegracaoTest;
import br.com.controlemedicamentos.auth.TokenService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Sem as chaves VAPID configuradas, o app funciona como antes e não guarda aparelhos. */
@IntegracaoTest
@AutoConfigureMockMvc
@Transactional
class PushDesligadoIT {

    @Autowired MockMvc mvc;
    @Autowired Cenario cenario;
    @Autowired TokenService tokens;
    @Autowired InscricaoPushRepository inscricoes;

    @Test
    void chavePublicaRetorna404() throws Exception {
        mvc.perform(get("/api/push/chave-publica"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Avisos no celular não estão ligados"));
    }

    @Test
    void inscreverNaoFazNada() throws Exception {
        String token = tokens.gerar(cenario.usuario("Felipe", "felipe@exemplo.com")).accessToken();
        mvc.perform(post("/api/push/inscricoes").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"endpoint\": \"%s\", \"keys\": {\"p256dh\": \"%s\", \"auth\": \"BTBZMqHH6r4Tts7J_aSIgg\"}}"
                                .formatted(PushIT.APARELHO_1, PushIT.P256DH)))
                .andExpect(status().isNoContent());

        assertThat(inscricoes.findAll()).isEmpty();
    }
}
