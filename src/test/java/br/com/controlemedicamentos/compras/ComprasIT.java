package br.com.controlemedicamentos.compras;

import br.com.controlemedicamentos.Cenario;
import br.com.controlemedicamentos.IntegracaoTest;
import br.com.controlemedicamentos.RelogioDeTeste;
import br.com.controlemedicamentos.auth.TokenService;
import br.com.controlemedicamentos.medicamento.Estoque;
import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.paciente.Paciente;
import br.com.controlemedicamentos.paciente.PapelVinculo;
import br.com.controlemedicamentos.posologia.Posologia;
import br.com.controlemedicamentos.posologia.PosologiaRepository;
import br.com.controlemedicamentos.usuario.Usuario;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static br.com.controlemedicamentos.Cenario.SP;
import static br.com.controlemedicamentos.Cenario.sp;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Lista de compras: o que acaba em até 7 dias (ou já está "Acabando"), de todos os pacientes da pessoa. */
@IntegracaoTest
@AutoConfigureMockMvc
@Transactional
class ComprasIT {

    static final LocalDate INICIO = LocalDate.of(2026, 12, 1);

    @Autowired MockMvc mvc;
    @Autowired Cenario cenario;
    @Autowired TokenService tokens;
    @Autowired RelogioDeTeste relogio;
    @Autowired PosologiaRepository posologias;

    Usuario felipe;
    String token;

    @BeforeEach
    void setUp() {
        felipe = cenario.usuario("Felipe", "felipe@exemplo.com");
        token = tokens.gerar(felipe).accessToken();   // antes de mexer no relógio
        Usuario ana = cenario.usuario("Ana", "ana@exemplo.com");

        Paciente maria = cenario.paciente("Dona Maria", felipe);
        remedio(maria, "Losartana", 3, "1");
        remedio(maria, "Vitamina D", 8, "1");               // 8 dias: fica de fora
        remedio(maria, "Metformina", 7, "1");               // 7 dias: entra
        Estoque calcio = remedio(maria, "Cálcio", 10, "1");  // 10 dias, mas avisa com 15: entra
        calcio.alterarDiasParaAviso(15);
        remedio(maria, "Meio", 2, "0.5");                    // 0,5 por dia, 2 no estoque: 4 dias
        Medicamento parado = remedio(maria, "Parado", 1, "1").getMedicamento();
        parado.desativar();
        Medicamento semReceita = cenario.medicamento(maria, "Sem receita");
        cenario.estoque(semReceita, 0, felipe);

        Paciente zeca = cenario.paciente("Zeca", ana);
        cenario.vinculo(felipe, zeca, PapelVinculo.FAMILIAR, true, false);
        remedio(zeca, "Insulina", 1, "1");

        Paciente rui = cenario.paciente("Rui", ana);
        cenario.vinculo(felipe, rui, PapelVinculo.FAMILIAR, true, false).revogar(Instant.parse("2026-02-01T00:00:00Z"));
        remedio(rui, "Do Rui", 1, "1");

        relogio.definir(sp(2026, 12, 20, 10, 0));
    }

    @AfterEach
    void tearDown() {
        relogio.voltarAoNormal();
    }

    @Test
    void juntaTodosOsPacientesDoUsuario() throws Exception {
        compras()
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].paciente", contains("Dona Maria", "Zeca")))
                .andExpect(jsonPath("$[1].itens[0].nome").value("Insulina"));
    }

    @Test
    void entraAte7DiasOuComSeloAcabando() throws Exception {
        compras().andExpect(jsonPath("$[0].itens[*].nome", contains("Losartana", "Meio", "Metformina", "Cálcio")))
                .andExpect(jsonPath("$[0].itens[0].diasRestantes").value(3))
                .andExpect(jsonPath("$[0].itens[0].estoque").value(3))
                .andExpect(jsonPath("$[0].itens[0].unidade").value("COMPRIMIDO"))
                .andExpect(jsonPath("$[0].itens[0].comprar").value(27));
    }

    @Test
    void meioComprimidoArredondaParaCima() throws Exception {
        compras().andExpect(jsonPath("$[0].itens[1].nome").value("Meio"))
                .andExpect(jsonPath("$[0].itens[1].diasRestantes").value(4))
                .andExpect(jsonPath("$[0].itens[1].comprar").value(13));
    }

    @Test
    void paradoESemReceitaNaoEntram() throws Exception {
        compras().andExpect(jsonPath("$[0].itens", hasSize(4)));
    }

    @Test
    void podeEditarSegueAPermissao() throws Exception {
        compras().andExpect(jsonPath("$[0].itens[0].podeEditar").value(true))
                .andExpect(jsonPath("$[1].itens[0].podeEditar").value(false));
    }

    @Test
    void vinculoRevogadoNaoEntra() throws Exception {
        compras().andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void semNadaParaComprarVemVazio() throws Exception {
        relogio.voltarAoNormal();
        String outra = tokens.gerar(cenario.usuario("Outra", "outra@exemplo.com")).accessToken();
        mvc.perform(get("/api/compras").header("Authorization", "Bearer " + outra))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    private Estoque remedio(Paciente p, String nome, int estoque, String porDose) {
        Medicamento m = cenario.medicamento(p, nome);
        Estoque e = cenario.estoque(m, estoque, felipe);
        posologias.save(Posologia.horariosFixos(m, new BigDecimal(porDose), List.of(LocalTime.of(8, 0)), INICIO, null, SP));
        return e;
    }

    private ResultActions compras() throws Exception {
        return mvc.perform(get("/api/compras").header("Authorization", "Bearer " + token));
    }
}
