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
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Agora: 05/12/2026 às 10:00 em São Paulo. Losartana às 08:00 e 20:00, 10 comprimidos.
 * Felipe é responsável; Ana é cuidadora (registra doses); João é familiar (só vê).
 */
@IntegracaoTest
@AutoConfigureMockMvc
@Transactional
class AgendaDosesIT {

    @Autowired MockMvc mvc;
    @Autowired Cenario cenario;
    @Autowired TokenService tokens;
    @Autowired RelogioDeTeste relogio;
    @Autowired DoseRepository doses;
    @Autowired MovimentacaoEstoqueRepository movimentacoes;

    Paciente maria;
    Medicamento losartana;
    Dose ontem20h, hoje08h, hoje20h, amanha08h;
    String tokenFelipe, tokenAna, tokenJoao, tokenEstranho;

    @BeforeEach
    void setUp() {
        Usuario felipe = cenario.usuario("Felipe", "felipe@exemplo.com");
        Usuario ana = cenario.usuario("Ana", "ana@exemplo.com");
        Usuario joao = cenario.usuario("João", "joao@exemplo.com");
        maria = cenario.paciente("Dona Maria", felipe);
        cenario.vinculo(ana, maria, PapelVinculo.CUIDADOR, true, true);
        cenario.vinculo(joao, maria, PapelVinculo.FAMILIAR, false, true);

        // Tokens com o relógio real: a validade do token é conferida com ele
        tokenFelipe = tokens.gerar(felipe).accessToken();
        tokenAna = tokens.gerar(ana).accessToken();
        tokenJoao = tokens.gerar(joao).accessToken();
        tokenEstranho = tokens.gerar(cenario.usuario("Estranho", "estranho@exemplo.com")).accessToken();

        losartana = cenario.medicamento(maria, "Losartana 50mg");
        cenario.estoque(losartana, 10, felipe);
        Posologia receita = cenario.horarios(losartana, LocalDate.of(2026, 12, 1), LocalTime.of(8, 0), LocalTime.of(20, 0));
        ontem20h = doses.save(new Dose(receita, sp(2026, 12, 4, 20, 0)));
        hoje08h = doses.save(new Dose(receita, sp(2026, 12, 5, 8, 0)));
        hoje20h = doses.save(new Dose(receita, sp(2026, 12, 5, 20, 0)));
        amanha08h = doses.save(new Dose(receita, sp(2026, 12, 6, 8, 0)));

        relogio.definir(sp(2026, 12, 5, 10, 0));
    }

    @AfterEach
    void tearDown() {
        relogio.voltarAoNormal();
    }

    // ---- agenda --------------------------------------------------------------------

    @Test
    void agendaDeHojeNoHorarioDoPaciente() throws Exception {
        chamar(get("/api/pacientes/{id}/agenda", maria.getId()), tokenJoao)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("2026-12-05"))
                .andExpect(jsonPath("$.doses", hasSize(2)))
                .andExpect(jsonPath("$.doses[0].horario").value("2026-12-05T08:00:00-03:00"))
                .andExpect(jsonPath("$.doses[0].medicamento").value("Losartana 50mg"))
                .andExpect(jsonPath("$.doses[0].status").value("PENDENTE"))
                .andExpect(jsonPath("$.doses[0].atrasada").value(true))
                .andExpect(jsonPath("$.doses[1].atrasada").value(false))
                .andExpect(jsonPath("$.resumo.pendentes").value(2))
                .andExpect(jsonPath("$.resumo.atrasadas").value(1));
    }

    @Test
    void agendaDeOutroDia() throws Exception {
        chamar(get("/api/pacientes/{id}/agenda", maria.getId()).param("data", "2026-12-04"), tokenFelipe)
                .andExpect(jsonPath("$.doses", hasSize(1)))
                .andExpect(jsonPath("$.doses[0].horario").value("2026-12-04T20:00:00-03:00"));
    }

    @Test
    void agendaDeTodosOsPacientes() throws Exception {
        Usuario felipe = cenario.usuario("Outro", "outro@exemplo.com");
        cenario.paciente("Seu José", felipe);   // de outra pessoa: não aparece

        chamar(get("/api/agenda"), tokenAna)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].paciente").value("Dona Maria"))
                .andExpect(jsonPath("$[0].doses", hasSize(2)));
    }

    @Test
    void semVinculoNaoVeAAgenda() throws Exception {
        chamar(get("/api/pacientes/{id}/agenda", maria.getId()), tokenEstranho).andExpect(status().isNotFound());
        chamar(get("/api/agenda"), tokenEstranho).andExpect(jsonPath("$", hasSize(0)));
    }

    // ---- tomei ---------------------------------------------------------------------

    @Test
    void tomarMarcaADoseEDaBaixaNoEstoque() throws Exception {
        chamar(post("/api/doses/{id}/tomar", hoje08h.getId())
                .content("{\"tomadaEm\": \"2026-12-05T08:10:00-03:00\"}"), tokenAna)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dose.status").value("TOMADA"))
                .andExpect(jsonPath("$.dose.tomadaEm").value("2026-12-05T08:10:00-03:00"))
                .andExpect(jsonPath("$.dose.registradaPor").value("Ana"))
                .andExpect(jsonPath("$.estoqueRestante").value(9))
                .andExpect(jsonPath("$.aviso").doesNotExist());

        assertThat(movimentacoes.existsByDoseIdAndTipo(hoje08h.getId(), TipoMovimentacao.BAIXA_DOSE)).isTrue();
    }

    @Test
    void semCorpoTomadaEmEhAgora() throws Exception {
        chamar(post("/api/doses/{id}/tomar", hoje08h.getId()), tokenFelipe)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dose.tomadaEm").value("2026-12-05T10:00:00-03:00"));
    }

    @Test
    void naoDaParaTomarDuasVezes() throws Exception {
        chamar(post("/api/doses/{id}/tomar", hoje08h.getId()), tokenFelipe).andExpect(status().isOk());

        chamar(post("/api/doses/{id}/tomar", hoje08h.getId()), tokenAna)
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void doseQueOJobMarcouComoPerdidaAindaPodeSerRegistrada() throws Exception {
        hoje08h.marcarPerdidaSeExpirou(sp(2026, 12, 5, 9, 0));

        chamar(post("/api/doses/{id}/tomar", hoje08h.getId()), tokenAna)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dose.status").value("TOMADA"));
    }

    @Test
    void semEstoqueSuficienteADoseValeMasAvisa() throws Exception {
        Medicamento vitamina = cenario.medicamento(maria, "Vitamina D");
        cenario.estoque(vitamina, 0, null);
        Dose dose = doses.save(new Dose(cenario.horarios(vitamina, LocalDate.of(2026, 12, 1), LocalTime.of(9, 0)),
                sp(2026, 12, 5, 9, 0)));

        chamar(post("/api/doses/{id}/tomar", dose.getId()), tokenAna)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dose.status").value("TOMADA"))
                .andExpect(jsonPath("$.estoqueRestante").value(0))
                .andExpect(jsonPath("$.aviso").exists());
    }

    @Test
    void horarioDeTomadaNoFuturoNaoVale() throws Exception {
        chamar(post("/api/doses/{id}/tomar", hoje08h.getId())
                .content("{\"tomadaEm\": \"2026-12-05T11:00:00-03:00\"}"), tokenAna)
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void doseDeAmanhaAindaNaoPodeSerRegistrada() throws Exception {
        chamar(post("/api/doses/{id}/tomar", amanha08h.getId()), tokenAna)
                .andExpect(status().isUnprocessableEntity());
    }

    // ---- pulei ---------------------------------------------------------------------

    @Test
    void pularGuardaOMotivoENaoMexeNoEstoque() throws Exception {
        chamar(post("/api/doses/{id}/pular", hoje08h.getId())
                .content("{\"motivo\": \"Pressão baixa\"}"), tokenAna)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dose.status").value("PULADA"))
                .andExpect(jsonPath("$.dose.observacao").value("Pressão baixa"))
                .andExpect(jsonPath("$.estoqueRestante").value(10));
    }

    @Test
    void pularSemMotivoRetorna400() throws Exception {
        chamar(post("/api/doses/{id}/pular", hoje08h.getId()).content("{\"motivo\": \" \"}"), tokenAna)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.motivo").exists());
    }

    // ---- quem pode -----------------------------------------------------------------

    @Test
    void familiarSemPermissaoDeRegistrarRecebe403() throws Exception {
        chamar(post("/api/doses/{id}/tomar", hoje08h.getId()), tokenJoao).andExpect(status().isForbidden());
        chamar(post("/api/doses/{id}/pular", hoje08h.getId()).content("{\"motivo\": \"x\"}"), tokenJoao)
                .andExpect(status().isForbidden());
    }

    @Test
    void semVinculoADoseNaoExiste() throws Exception {
        chamar(post("/api/doses/{id}/tomar", hoje08h.getId()), tokenEstranho)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Dose não encontrada"));
    }

    private ResultActions chamar(MockHttpServletRequestBuilder req, String token) throws Exception {
        return mvc.perform(req.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON));
    }
}
