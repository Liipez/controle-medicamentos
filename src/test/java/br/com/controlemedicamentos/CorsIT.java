package br.com.controlemedicamentos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * O navegador pergunta antes ("preflight") se o site do front pode chamar a API.
 * Só o endereço configurado em CORS_ORIGENS recebe "pode".
 */
@IntegracaoTest
@AutoConfigureMockMvc
class CorsIT {

    @Autowired MockMvc mvc;

    @Test
    void preflightDaOrigemLiberadaPassa() throws Exception {
        mvc.perform(options("/api/pacientes")
                        .header("Origin", "http://localhost:4200")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4200"));
    }

    @Test
    void origemDesconhecidaEBloqueada() throws Exception {
        mvc.perform(options("/api/pacientes")
                        .header("Origin", "https://site-malicioso.com")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }
}
