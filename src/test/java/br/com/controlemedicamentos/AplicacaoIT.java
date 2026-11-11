package br.com.controlemedicamentos;

import br.com.controlemedicamentos.auth.TokenService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Subir o contexto já prova bastante: o Flyway aplicou as migrations e o Hibernate
 * (ddl-auto=validate) conferiu que todas as entidades batem com o schema.
 */
@IntegracaoTest
@AutoConfigureMockMvc
class AplicacaoIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    JwtEncoder jwtEncoder;

    @Test
    void healthEhPublico() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void documentacaoOpenApiEhPublica() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Controle de Medicamentos API"));
    }

    @Test
    void rotaDaApiSemTokenRetorna401() throws Exception {
        mvc.perform(get("/api/pacientes"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenValidoPassaPelaAutenticacao() throws Exception {
        // Ainda não há controller: com token válido a resposta é 404, não 401.
        mvc.perform(get("/api/pacientes").header("Authorization", "Bearer " + gerarToken()))
                .andExpect(status().isNotFound());
    }

    @Test
    void tokenAdulteradoRetorna401() throws Exception {
        String token = gerarToken();
        String adulterado = token.substring(0, token.length() - 4) + "AAAA";
        mvc.perform(get("/api/pacientes").header("Authorization", "Bearer " + adulterado))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenDeOutroEmissorRetorna401() throws Exception {
        Instant agora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("outro-sistema")
                .subject("00000000-0000-0000-0000-000000000001")
                .issuedAt(agora)
                .expiresAt(agora.plusSeconds(300))
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();

        mvc.perform(get("/api/pacientes").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    private String gerarToken() {
        Instant agora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(TokenService.EMISSOR)
                .subject("00000000-0000-0000-0000-000000000001")
                .issuedAt(agora)
                .expiresAt(agora.plusSeconds(300))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
