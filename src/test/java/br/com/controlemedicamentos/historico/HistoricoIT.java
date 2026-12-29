package br.com.controlemedicamentos.historico;

import br.com.controlemedicamentos.IntegracaoTest;
import br.com.controlemedicamentos.paciente.Paciente;
import br.com.controlemedicamentos.paciente.PacienteRepository;
import br.com.controlemedicamentos.usuario.Usuario;
import br.com.controlemedicamentos.usuario.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Leitura do histórico: ordem, dia no fuso, páginas de 50, acesso e conta apagada. */
@IntegracaoTest
@AutoConfigureMockMvc
@Transactional
class HistoricoIT {

    @Autowired MockMvc mvc;
    @Autowired HistoricoService historico;
    @Autowired PacienteRepository pacientes;
    @Autowired UsuarioRepository usuarios;
    @Autowired EntityManager em;

    String tokenFelipe;
    String pacienteId;
    Paciente paciente;
    Usuario felipe;

    @BeforeEach
    void setUp() throws Exception {
        tokenFelipe = cadastrar("felipe@exemplo.com", "Felipe");
        pacienteId = JsonPath.read(mvc.perform(post("/api/pacientes").header("Authorization", "Bearer " + tokenFelipe)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nome\": \"Dona Maria\"}"))
                .andReturn().getResponse().getContentAsString(), "$.id");
        paciente = pacientes.findById(UUID.fromString(pacienteId)).orElseThrow();
        felipe = usuarios.findByEmail("felipe@exemplo.com").orElseThrow();
    }

    @Test
    void listaDoMaisRecenteParaOMaisAntigoComDiaNoFuso() throws Exception {
        // 01:30 UTC do dia 27 = 22:30 do dia 26 em São Paulo
        registrar(TipoEvento.PACIENTE_EDITADO, felipe, "2026-12-27T01:30:00Z");
        registrar(TipoEvento.PESSOA_SAIU, felipe, "2026-12-25T12:00:00Z");
        registrar(TipoEvento.PESSOA_ENTROU, felipe, "2026-12-26T12:00:00Z");

        historico(tokenFelipe, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventos", hasSize(3)))
                .andExpect(jsonPath("$.eventos[0].frase").value("Felipe editou os dados do paciente"))
                .andExpect(jsonPath("$.eventos[0].dia").value("2026-12-26"))
                .andExpect(jsonPath("$.eventos[1].frase").value("Felipe aceitou o convite e passou a ajudar"))
                .andExpect(jsonPath("$.eventos[2].frase").value("Felipe saiu"))
                .andExpect(jsonPath("$.temMais").value(false));
    }

    @Test
    void paginaDe50ComTemMais() throws Exception {
        Instant base = Instant.parse("2026-12-01T12:00:00Z");
        for (int i = 0; i < 51; i++) {
            historico.registrar(paciente, TipoEvento.PACIENTE_EDITADO, felipe, DetalheEvento.nenhum(), base.plusSeconds(i));
        }
        em.flush();

        String primeira = historico(tokenFelipe, "")
                .andExpect(jsonPath("$.eventos", hasSize(50)))
                .andExpect(jsonPath("$.temMais").value(true))
                .andReturn().getResponse().getContentAsString();
        List<String> ids = JsonPath.read(primeira, "$.eventos[*].id");

        historico(tokenFelipe, "?antesDe=" + ids.get(49))
                .andExpect(jsonPath("$.eventos", hasSize(1)))
                .andExpect(jsonPath("$.temMais").value(false));
    }

    @Test
    void semVinculoRetorna404() throws Exception {
        String outro = cadastrar("outro@exemplo.com", "Outro");
        historico(outro, "").andExpect(status().isNotFound());
    }

    @Test
    void autorComContaApagadaViraAlguem() throws Exception {
        String tokenBia = cadastrar("bia@exemplo.com", "Bia");
        Usuario bia = usuarios.findByEmail("bia@exemplo.com").orElseThrow();
        registrar(TipoEvento.PESSOA_ENTROU, bia, "2026-12-26T12:00:00Z");

        mvc.perform(delete("/api/usuarios/me").header("Authorization", "Bearer " + tokenBia)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"senha\": \"senha-de-teste\"}"))
                .andExpect(status().isNoContent());
        em.flush();
        em.clear();

        historico(tokenFelipe, "")
                .andExpect(jsonPath("$.eventos[0].frase").value("Alguém aceitou o convite e passou a ajudar"));
    }

    private void registrar(TipoEvento tipo, Usuario autor, String quando) {
        historico.registrar(paciente, tipo, autor, DetalheEvento.nenhum(), Instant.parse(quando));
        em.flush();
    }

    private ResultActions historico(String token, String query) throws Exception {
        return mvc.perform(get("/api/pacientes/{id}/historico" + query, pacienteId)
                .header("Authorization", "Bearer " + token));
    }

    private String cadastrar(String email, String nome) throws Exception {
        String resposta = mvc.perform(post("/api/auth/cadastro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "%s", "email": "%s", "senha": "senha-de-teste",
                                 "aceitouTermosDeUso": true, "aceitouTratamentoDadosSaude": true}
                                """.formatted(nome, email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resposta, "$.accessToken");
    }
}
