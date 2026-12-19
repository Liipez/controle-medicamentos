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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

import static br.com.controlemedicamentos.Cenario.sp;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Agora: 05/12/2026 às 10:00 em São Paulo. Painel padrão: 29/11 a 05/12 (7 dias).
 *
 * <pre>
 * Losartana (2x/dia, 6 comprimidos = 3 dias → acabando)
 *   01/12 08:00 tomada · 01/12 20:00 pulada · 02/12 08:00 perdida · 05/12 20:00 por vir
 * Vitamina D (1x/dia, 100 comprimidos → tranquilo)
 *   03/12 08:00 tomada
 * </pre>
 */
@IntegracaoTest
@AutoConfigureMockMvc
@Transactional
class PainelIT {

    @Autowired MockMvc mvc;
    @Autowired Cenario cenario;
    @Autowired TokenService tokens;
    @Autowired RelogioDeTeste relogio;
    @Autowired DoseRepository doses;

    Paciente maria;
    String tokenFelipe, tokenEstranho;

    @BeforeEach
    void setUp() {
        Usuario felipe = cenario.usuario("Felipe", "felipe@exemplo.com");
        maria = cenario.paciente("Dona Maria", felipe);
        tokenFelipe = tokens.gerar(felipe).accessToken();   // relógio real: o token precisa valer agora
        tokenEstranho = tokens.gerar(cenario.usuario("Estranho", "estranho@exemplo.com")).accessToken();

        Medicamento losartanaMed = cenario.medicamento(maria, "Losartana 50mg");
        Medicamento vitaminaMed = cenario.medicamento(maria, "Vitamina D");
        cenario.estoque(losartanaMed, 6, felipe);
        cenario.estoque(vitaminaMed, 100, felipe);
        Posologia losartana = cenario.horarios(losartanaMed, LocalDate.of(2026, 11, 30), LocalTime.of(8, 0), LocalTime.of(20, 0));
        Posologia vitamina = cenario.horarios(vitaminaMed, LocalDate.of(2026, 12, 3), LocalTime.of(8, 0));
        Instant agora = sp(2026, 12, 5, 10, 0);

        dose(losartana, sp(2026, 12, 1, 8, 0)).marcarTomada(felipe, sp(2026, 12, 1, 8, 10), agora);
        dose(losartana, sp(2026, 12, 1, 20, 0)).marcarPulada(felipe, "Pressão baixa", agora);
        dose(losartana, sp(2026, 12, 2, 8, 0)).marcarPerdidaSeExpirou(agora);
        dose(losartana, sp(2026, 12, 5, 20, 0));
        dose(vitamina, sp(2026, 12, 3, 8, 0)).marcarTomada(felipe, sp(2026, 12, 3, 8, 0), agora);

        relogio.definir(agora);
    }

    @AfterEach
    void tearDown() {
        relogio.voltarAoNormal();
    }

    @Test
    void painelPadraoMostraOsUltimos7Dias() throws Exception {
        painel(tokenFelipe, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paciente").value("Dona Maria"))
                .andExpect(jsonPath("$.de").value("2026-11-29"))
                .andExpect(jsonPath("$.ate").value("2026-12-05"))
                // geral: 5 doses, 2 tomadas de 4 que já venceram = 50%
                .andExpect(jsonPath("$.geral.total").value(5))
                .andExpect(jsonPath("$.geral.tomadas").value(2))
                .andExpect(jsonPath("$.geral.pendentes").value(1))
                .andExpect(jsonPath("$.geral.adesao").value(50));
    }

    @Test
    void diaADiaTemTodosOsDiasMesmoSemDose() throws Exception {
        painel(tokenFelipe, "")
                .andExpect(jsonPath("$.porDia", hasSize(7)))
                .andExpect(jsonPath("$.porDia[0].data").value("2026-11-29"))
                .andExpect(jsonPath("$.porDia[0].numeros.total").value(0))
                .andExpect(jsonPath("$.porDia[0].numeros.adesao").value(nullValue()))
                // 01/12: uma tomada e uma pulada
                .andExpect(jsonPath("$.porDia[2].data").value("2026-12-01"))
                .andExpect(jsonPath("$.porDia[2].numeros.adesao").value(50))
                // 02/12: perdida
                .andExpect(jsonPath("$.porDia[3].numeros.adesao").value(0))
                // 05/12: só a das 20h, que ainda não chegou
                .andExpect(jsonPath("$.porDia[6].numeros.pendentes").value(1))
                .andExpect(jsonPath("$.porDia[6].numeros.adesao").value(nullValue()));
    }

    @Test
    void porMedicamentoEEstoqueAcabando() throws Exception {
        painel(tokenFelipe, "")
                .andExpect(jsonPath("$.porMedicamento[0].medicamento").value("Losartana 50mg"))
                .andExpect(jsonPath("$.porMedicamento[0].numeros.adesao").value(33))
                .andExpect(jsonPath("$.porMedicamento[1].numeros.adesao").value(100))
                .andExpect(jsonPath("$.estoqueBaixo", hasSize(1)))
                .andExpect(jsonPath("$.estoqueBaixo[0].nome").value("Losartana 50mg"))
                .andExpect(jsonPath("$.estoqueBaixo[0].diasRestantes").value(3));
    }

    @Test
    void escolherOutroPeriodo() throws Exception {
        painel(tokenFelipe, "?dias=3")
                .andExpect(jsonPath("$.de").value("2026-12-03"))
                .andExpect(jsonPath("$.porDia", hasSize(3)))
                .andExpect(jsonPath("$.geral.total").value(2));

        painel(tokenFelipe, "?dias=0").andExpect(status().isUnprocessableEntity());
        painel(tokenFelipe, "?dias=91").andExpect(status().isUnprocessableEntity());
    }

    @Test
    void estranhoNaoVe() throws Exception {
        painel(tokenEstranho, "").andExpect(status().isNotFound());
    }

    private ResultActions painel(String token, String query) throws Exception {
        return mvc.perform(get("/api/pacientes/" + maria.getId() + "/painel" + query)
                .header("Authorization", "Bearer " + token));
    }

    private Dose dose(Posologia p, Instant quando) {
        return doses.save(new Dose(p, quando));
    }
}
