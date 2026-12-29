package br.com.controlemedicamentos.relatorio;

import br.com.controlemedicamentos.Cenario;
import br.com.controlemedicamentos.IntegracaoTest;
import br.com.controlemedicamentos.RelogioDeTeste;
import br.com.controlemedicamentos.auth.TokenService;
import br.com.controlemedicamentos.dose.Dose;
import br.com.controlemedicamentos.dose.DoseRepository;
import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.paciente.Paciente;
import br.com.controlemedicamentos.posologia.Posologia;
import br.com.controlemedicamentos.usuario.Usuario;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

import static br.com.controlemedicamentos.Cenario.sp;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Calendário do mês: um dia por dia, com a adesão do Painel, no fuso do paciente. */
@IntegracaoTest
@AutoConfigureMockMvc
@Transactional
class CalendarioIT {

    @Autowired MockMvc mvc;
    @Autowired Cenario cenario;
    @Autowired TokenService tokens;
    @Autowired RelogioDeTeste relogio;
    @Autowired DoseRepository doses;
    @Autowired JdbcTemplate jdbc;

    Paciente maria;
    Posologia receita;
    Usuario felipe;
    String token, estranho;
    Instant agora = sp(2026, 12, 20, 10, 0);

    @BeforeEach
    void setUp() {
        felipe = cenario.usuario("Felipe", "felipe@exemplo.com");
        maria = cenario.paciente("Dona Maria", felipe);
        token = tokens.gerar(felipe).accessToken();   // antes de mexer no relógio, senão nasce vencido
        estranho = tokens.gerar(cenario.usuario("Estranho", "estranho@exemplo.com")).accessToken();
        Medicamento losartana = cenario.medicamento(maria, "Losartana");
        doses.flush();   // grava o remédio antes de mudar a data de cadastro dele
        jdbc.update("UPDATE medicamento SET criado_em = ? WHERE id = ?",
                Timestamp.from(Instant.parse("2026-10-15T12:00:00Z")), losartana.getId());
        receita = cenario.horarios(losartana, LocalDate.of(2026, 10, 15),
                LocalTime.of(8, 0), LocalTime.of(12, 0), LocalTime.of(18, 0), LocalTime.of(23, 30));
        relogio.definir(agora);
    }

    @AfterEach
    void tearDown() {
        relogio.voltarAoNormal();
    }

    @Test
    void umDiaPorDiaDoMesComAdesao() throws Exception {
        tomada(sp(2026, 12, 1, 8, 0));
        tomada(sp(2026, 12, 1, 12, 0));
        tomada(sp(2026, 12, 1, 18, 0));
        doses.save(new Dose(receita, sp(2026, 12, 1, 23, 30))).marcarPerdidaSeExpirou(agora);

        calendario("?mes=2026-12")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mes").value("2026-12"))
                .andExpect(jsonPath("$.primeiroMes").value("2026-10"))
                .andExpect(jsonPath("$.mesAtual").value("2026-12"))
                .andExpect(jsonPath("$.dias", hasSize(31)))
                .andExpect(jsonPath("$.dias[0].data").value("2026-12-01"))
                .andExpect(jsonPath("$.dias[0].numeros.total").value(4))
                .andExpect(jsonPath("$.dias[0].numeros.adesao").value(75))
                .andExpect(jsonPath("$.dias[1].numeros.adesao").value(nullValue()));
    }

    @Test
    void semMesEhOMesAtual() throws Exception {
        calendario("").andExpect(jsonPath("$.mes").value("2026-12")).andExpect(jsonPath("$.dias", hasSize(31)));
    }

    @Test
    void dosePertoDaMeiaNoiteContaNoDiaDoPaciente() throws Exception {
        // 23:30 em São Paulo do dia 10 = 02:30 UTC do dia 11
        tomada(sp(2026, 12, 10, 23, 30));

        calendario("?mes=2026-12")
                .andExpect(jsonPath("$.dias[9].numeros.total").value(1))
                .andExpect(jsonPath("$.dias[10].numeros.total").value(0));
    }

    @Test
    void mesAnteriorTambemVale() throws Exception {
        calendario("?mes=2026-11").andExpect(status().isOk()).andExpect(jsonPath("$.dias", hasSize(30)));
    }

    @Test
    void mesFuturoRetorna422() throws Exception {
        calendario("?mes=2027-01")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("Esse mês ainda não chegou"));
    }

    @Test
    void mesInvalidoRetorna400() throws Exception {
        calendario("?mes=dezembro").andExpect(status().isBadRequest());
    }

    @Test
    void semVinculoRetorna404() throws Exception {
        mvc.perform(get("/api/pacientes/{id}/calendario", maria.getId()).header("Authorization", "Bearer " + estranho))
                .andExpect(status().isNotFound());
    }

    private void tomada(Instant quando) {
        doses.save(new Dose(receita, quando)).marcarTomada(felipe, quando, agora);
    }

    private ResultActions calendario(String query) throws Exception {
        return mvc.perform(get("/api/pacientes/{id}/calendario" + query, maria.getId())
                .header("Authorization", "Bearer " + token));
    }
}
