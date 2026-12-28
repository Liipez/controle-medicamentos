package br.com.controlemedicamentos.dose;

import br.com.controlemedicamentos.Cenario;
import br.com.controlemedicamentos.IntegracaoTest;
import br.com.controlemedicamentos.RelogioDeTeste;
import br.com.controlemedicamentos.auth.TokenService;
import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.medicamento.MovimentacaoEstoqueRepository;
import br.com.controlemedicamentos.medicamento.TipoMovimentacao;
import br.com.controlemedicamentos.paciente.Paciente;
import br.com.controlemedicamentos.paciente.PapelVinculo;
import br.com.controlemedicamentos.posologia.Posologia;
import br.com.controlemedicamentos.usuario.Usuario;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;

import static br.com.controlemedicamentos.Cenario.sp;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Desfazer um "Tomei" ou "Pulei" marcado sem querer.
 * Dose da Losartana às 08:00 de 21/12/2026 (tolerância de 30 min), 10 comprimidos.
 * Felipe é responsável; João é familiar e não pode registrar dose.
 */
@IntegracaoTest
@AutoConfigureMockMvc
@Transactional
class DesfazerDoseIT {

    @Autowired MockMvc mvc;
    @Autowired Cenario cenario;
    @Autowired TokenService tokens;
    @Autowired RelogioDeTeste relogio;
    @Autowired DoseRepository doses;
    @Autowired MovimentacaoEstoqueRepository movimentacoes;

    Medicamento losartana;
    Dose dose;
    String tokenFelipe, tokenJoao;

    @BeforeEach
    void setUp() {
        Usuario felipe = cenario.usuario("Felipe", "felipe@exemplo.com");
        Usuario joao = cenario.usuario("João", "joao@exemplo.com");
        Paciente maria = cenario.paciente("Dona Maria", felipe);
        cenario.vinculo(joao, maria, PapelVinculo.FAMILIAR, false, true);
        tokenFelipe = tokens.gerar(felipe).accessToken();
        tokenJoao = tokens.gerar(joao).accessToken();

        losartana = cenario.medicamento(maria, "Losartana 50mg");
        cenario.estoque(losartana, 10, felipe);
        Posologia receita = cenario.horarios(losartana, LocalDate.of(2026, 12, 1), LocalTime.of(8, 0));
        dose = doses.save(new Dose(receita, sp(2026, 12, 21, 8, 0)));
        relogio.definir(sp(2026, 12, 21, 8, 5));
    }

    @AfterEach
    void tearDown() {
        relogio.voltarAoNormal();
    }

    @Test
    void desfazerDoseTomadaVoltaParaPendenteEDevolveOEstoque() throws Exception {
        tomar().andExpect(jsonPath("$.estoqueRestante").value(9));
        relogio.definir(sp(2026, 12, 21, 8, 10));

        desfazer(tokenFelipe)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dose.status").value("PENDENTE"))
                .andExpect(jsonPath("$.dose.tomadaEm").doesNotExist())
                .andExpect(jsonPath("$.dose.registradaPor").doesNotExist())
                .andExpect(jsonPath("$.estoqueRestante").value(10));

        assertThat(movimentacoes.findAll()).anyMatch(m -> m.getTipo() == TipoMovimentacao.ESTORNO_DOSE
                && m.getDose() != null && m.getDose().getId().equals(dose.getId()));
    }

    @Test
    void desfazerETomarDeNovoBaixaOEstoqueDeNovo() throws Exception {
        tomar();
        desfazer(tokenFelipe);
        tomar().andExpect(status().isOk()).andExpect(jsonPath("$.estoqueRestante").value(9));

        chamar(get("/api/medicamentos/{id}/estoque", losartana.getId()), tokenFelipe)
                .andExpect(jsonPath("$.quantidade").value(9));
    }

    @Test
    void desfazerDepoisDaToleranciaVoltaComoPerdida() throws Exception {
        tomar();
        relogio.definir(sp(2026, 12, 21, 10, 0));

        desfazer(tokenFelipe).andExpect(status().isOk()).andExpect(jsonPath("$.dose.status").value("PERDIDA"));
    }

    @Test
    void desfazerDosePuladaNaoMexeNoEstoque() throws Exception {
        chamar(post("/api/doses/{id}/pular", dose.getId()).content("{\"motivo\": \"enjoo\"}"), tokenFelipe)
                .andExpect(status().isOk());
        long antes = movimentacoes.count();

        desfazer(tokenFelipe)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dose.status").value("PENDENTE"))
                .andExpect(jsonPath("$.dose.observacao").doesNotExist())
                .andExpect(jsonPath("$.estoqueRestante").value(10));
        assertThat(movimentacoes.count()).isEqualTo(antes);
    }

    @Test
    void desfazerAteOFimDoDiaSeguinteFunciona() throws Exception {
        tomar();
        relogio.definir(sp(2026, 12, 22, 23, 59));

        desfazer(tokenFelipe).andExpect(status().isOk());
    }

    @Test
    void desfazerDepoisDoDiaSeguinteDa422() throws Exception {
        tomar();
        relogio.definir(sp(2026, 12, 23, 0, 1));

        desfazer(tokenFelipe)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("Só dá para desfazer até o fim do dia seguinte"));
    }

    @Test
    void desfazerDosePendenteDa422() throws Exception {
        desfazer(tokenFelipe).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void desfazerSemPermissaoDeRegistrarDa403() throws Exception {
        tomar();
        desfazer(tokenJoao).andExpect(status().isForbidden());
    }

    private ResultActions tomar() throws Exception {
        return chamar(post("/api/doses/{id}/tomar", dose.getId()), tokenFelipe);
    }

    private ResultActions desfazer(String token) throws Exception {
        return chamar(post("/api/doses/{id}/desfazer", dose.getId()), token);
    }

    private ResultActions chamar(MockHttpServletRequestBuilder req, String token) throws Exception {
        return mvc.perform(req.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON));
    }
}
