package br.com.controlemedicamentos.privacidade;

import br.com.controlemedicamentos.Cenario;
import br.com.controlemedicamentos.IntegracaoTest;
import br.com.controlemedicamentos.auth.TokenService;
import br.com.controlemedicamentos.dose.Dose;
import br.com.controlemedicamentos.dose.DoseRepository;
import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.medicamento.MedicamentoRepository;
import br.com.controlemedicamentos.paciente.Paciente;
import br.com.controlemedicamentos.paciente.PacienteRepository;
import br.com.controlemedicamentos.paciente.PapelVinculo;
import br.com.controlemedicamentos.paciente.VinculoCuidadoRepository;
import br.com.controlemedicamentos.posologia.Posologia;
import br.com.controlemedicamentos.usuario.Consentimento;
import br.com.controlemedicamentos.usuario.ConsentimentoRepository;
import br.com.controlemedicamentos.usuario.TipoConsentimento;
import br.com.controlemedicamentos.usuario.Usuario;
import br.com.controlemedicamentos.usuario.UsuarioRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;

import static br.com.controlemedicamentos.Cenario.sp;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Felipe é RESPONSÁVEL pela Dona Maria (Ana também cuida dela) e FAMILIAR do Seu João,
 * que é responsabilidade do Carlos. Felipe já marcou uma dose do Seu João.
 */
@IntegracaoTest
@AutoConfigureMockMvc
@Transactional
class PrivacidadeIT {

    @Autowired MockMvc mvc;
    @Autowired Cenario cenario;
    @Autowired TokenService tokens;
    @Autowired EntityManager em;
    @Autowired UsuarioRepository usuarios;
    @Autowired ConsentimentoRepository consentimentos;
    @Autowired PacienteRepository pacientes;
    @Autowired VinculoCuidadoRepository vinculos;
    @Autowired MedicamentoRepository medicamentos;
    @Autowired DoseRepository doses;

    Usuario felipe, ana, carlos;
    Paciente maria, joao;
    Medicamento losartana;
    Dose doseDoJoao;
    String token;

    @BeforeEach
    void setUp() {
        felipe = cenario.usuario("Felipe", "felipe@exemplo.com");
        ana = cenario.usuario("Ana", "ana@exemplo.com");
        carlos = cenario.usuario("Carlos", "carlos@exemplo.com");
        consentimentos.save(new Consentimento(felipe, TipoConsentimento.TERMOS_DE_USO, "2026-11", sp(2026, 11, 1, 9, 0)));

        maria = cenario.paciente("Dona Maria", felipe);
        cenario.vinculo(ana, maria, PapelVinculo.CUIDADOR, false, true);
        losartana = cenario.medicamento(maria, "Losartana 50mg");
        cenario.estoque(losartana, 30, felipe);
        Posologia receitaMaria = cenario.horarios(losartana, LocalDate.of(2026, 12, 1), LocalTime.of(8, 0));
        doses.save(new Dose(receitaMaria, sp(2026, 12, 1, 8, 0)));

        joao = cenario.paciente("Seu João", carlos);
        cenario.vinculo(felipe, joao, PapelVinculo.FAMILIAR, true, true);
        Posologia receitaJoao = cenario.horarios(cenario.medicamento(joao, "Metformina"),
                LocalDate.of(2026, 12, 1), LocalTime.of(8, 0));
        doseDoJoao = doses.save(new Dose(receitaJoao, sp(2026, 12, 1, 8, 0)));
        doseDoJoao.marcarTomada(felipe, sp(2026, 12, 1, 8, 5), sp(2026, 12, 1, 8, 6));
        em.flush();

        token = tokens.gerar(felipe).accessToken();
    }

    @Test
    void exportaTudoQueEleCadastrouMasNaoOsDadosDePacientesDeOutros() throws Exception {
        mvc.perform(get("/api/usuarios/me/dados").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"meus-dados.json\""))
                .andExpect(jsonPath("$.conta.email").value("felipe@exemplo.com"))
                .andExpect(jsonPath("$.conta.senhaHash").doesNotExist())
                .andExpect(jsonPath("$.consentimentos[0].tipo").value("TERMOS_DE_USO"))
                .andExpect(jsonPath("$.vinculos", hasSize(2)))
                .andExpect(jsonPath("$.vinculos[?(@.paciente == 'Seu João')].papel").value("FAMILIAR"))
                // Só a Dona Maria vem completa: o Seu João é responsabilidade do Carlos
                .andExpect(jsonPath("$.pacientesSobSuaResponsabilidade", hasSize(1)))
                .andExpect(jsonPath("$.pacientesSobSuaResponsabilidade[0].nome").value("Dona Maria"))
                .andExpect(jsonPath("$.pacientesSobSuaResponsabilidade[0].medicamentos[0].nome").value("Losartana 50mg"))
                .andExpect(jsonPath("$.pacientesSobSuaResponsabilidade[0].medicamentos[0].estoqueAtual").value(30))
                .andExpect(jsonPath("$.pacientesSobSuaResponsabilidade[0].medicamentos[0].posologias", hasSize(1)))
                .andExpect(jsonPath("$.pacientesSobSuaResponsabilidade[0].medicamentos[0].movimentacoesDeEstoque", hasSize(1)))
                .andExpect(jsonPath("$.pacientesSobSuaResponsabilidade[0].doses", hasSize(1)));
    }

    @Test
    void senhaErradaNaoApagaNada() throws Exception {
        excluir("{\"senha\": \"senha-errada\"}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Senha incorreta"));

        assertThat(usuarios.findById(felipe.getId())).isPresent();
        assertThat(pacientes.findById(maria.getId())).isPresent();
    }

    @Test
    void semSenhaRetorna400() throws Exception {
        excluir("{}").andExpect(status().isBadRequest());
    }

    @Test
    void apagarContaLevaSeusPacientesMasPreservaOsDosOutros() throws Exception {
        excluir("{\"senha\": \"senha-123\"}").andExpect(status().isNoContent());

        // A conta e o que era dele somem
        assertThat(usuarios.findById(felipe.getId())).isEmpty();
        assertThat(consentimentos.findByUsuarioIdOrderByAceitoEm(felipe.getId())).isEmpty();
        assertThat(pacientes.findById(maria.getId())).isEmpty();
        assertThat(medicamentos.findById(losartana.getId())).isEmpty();
        assertThat(vinculos.findByUsuarioIdOrderByCriadoEm(ana.getId())).isEmpty();   // Ana perdeu o vínculo com a Maria

        // O Seu João (do Carlos) continua, e a dose que Felipe marcou também, só sem o nome dele
        assertThat(pacientes.findById(joao.getId())).isPresent();
        Dose dose = doses.findById(doseDoJoao.getId()).orElseThrow();
        assertThat(dose.getRegistradaPor()).isNull();
        assertThat(usuarios.findById(ana.getId())).isPresent();

        // O token antigo não serve mais
        mvc.perform(get("/api/usuarios/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/usuarios/me/dados").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    private ResultActions excluir(String corpo) throws Exception {
        return mvc.perform(delete("/api/usuarios/me")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo));
    }
}
