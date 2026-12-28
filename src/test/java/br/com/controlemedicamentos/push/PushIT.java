package br.com.controlemedicamentos.push;

import br.com.controlemedicamentos.Cenario;
import br.com.controlemedicamentos.IntegracaoTest;
import br.com.controlemedicamentos.auth.TokenService;
import br.com.controlemedicamentos.dose.Dose;
import br.com.controlemedicamentos.dose.DoseRepository;
import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.notificacao.CanalNotificacao;
import br.com.controlemedicamentos.notificacao.DespachoNotificacoes;
import br.com.controlemedicamentos.notificacao.NotificacaoRepository;
import br.com.controlemedicamentos.notificacao.NotificacaoService;
import br.com.controlemedicamentos.notificacao.StatusNotificacao;
import br.com.controlemedicamentos.notificacao.TipoNotificacao;
import br.com.controlemedicamentos.paciente.Paciente;
import br.com.controlemedicamentos.posologia.Posologia;
import br.com.controlemedicamentos.usuario.Usuario;
import br.com.controlemedicamentos.usuario.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Avisos no celular: inscrição de aparelhos e entrega pelo canal PUSH. */
@IntegracaoTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = {
        "app.notificacoes.push.habilitado=true",
        "app.notificacoes.push.chave-publica=" + PushIT.CHAVE_PUBLICA,
        "app.notificacoes.push.chave-privada=82Ro-0LFE5_6Dffyv2GMuxcb1ztsSPuL0FjtbelRUOk"
})
class PushIT {

    static final String CHAVE_PUBLICA =
            "BM6BVWtm_9fm4uBB9ykrHRTuenP9kCUj94vOwRKLOvtHjF5BK6GElSNu9HmmuboFV7BACYUsh8TtA3FuGjFbB0Y";
    static final String APARELHO_1 = "https://fcm.googleapis.com/fcm/send/aparelho-1";
    static final String APARELHO_2 = "https://updates.push.services.mozilla.com/wpush/v2/aparelho-2";
    /** Uma chave pública de aparelho válida (a do exemplo da RFC 8291). */
    static final String P256DH = "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";

    @TestConfiguration
    static class Config {
        @Bean
        @Primary
        TransporteFalso transporteFalso() {
            return new TransporteFalso();
        }
    }

    @Autowired MockMvc mvc;
    @Autowired Cenario cenario;
    @Autowired TokenService tokens;
    @Autowired TransporteFalso transporte;
    @Autowired InscricaoPushRepository inscricoes;
    @Autowired NotificacaoService notificacoes;
    @Autowired NotificacaoRepository repositorio;
    @Autowired DespachoNotificacoes despacho;
    @Autowired DoseRepository doses;
    @Autowired UsuarioRepository usuarios;

    Usuario felipe;
    Usuario ana;
    String tokenFelipe;
    String tokenAna;

    @BeforeEach
    void setUp() {
        transporte.limpar();
        felipe = cenario.usuario("Felipe", "felipe@exemplo.com");
        ana = cenario.usuario("Ana", "ana@exemplo.com");
        tokenFelipe = tokens.gerar(felipe).accessToken();
        tokenAna = tokens.gerar(ana).accessToken();
    }

    @Test
    void chavePublicaEhPublica() throws Exception {
        mvc.perform(get("/api/push/chave-publica"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.chave").value(CHAVE_PUBLICA));
    }

    @Test
    void inscreverDuasVezesNaoDuplica() throws Exception {
        inscrever(tokenFelipe, APARELHO_1).andExpect(status().isNoContent());
        inscrever(tokenFelipe, APARELHO_1).andExpect(status().isNoContent());

        assertThat(inscricoes.findAll()).singleElement()
                .satisfies(i -> assertThat(i.getUsuario().getId()).isEqualTo(felipe.getId()));
    }

    @Test
    void endpointPassaParaQuemInscreveuPorUltimo() throws Exception {
        inscrever(tokenFelipe, APARELHO_1);
        inscrever(tokenAna, APARELHO_1);

        assertThat(inscricoes.findAll()).singleElement()
                .satisfies(i -> assertThat(i.getUsuario().getId()).isEqualTo(ana.getId()));
    }

    @Test
    void endpointForaDosServicosDePushRetorna422() throws Exception {
        inscrever(tokenFelipe, "https://meu-servidor.interno/qualquer-coisa")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("Este endereço de aviso não é de um serviço de push conhecido"));
        inscrever(tokenFelipe, "http://fcm.googleapis.com/fcm/send/x").andExpect(status().isUnprocessableEntity());
        assertThat(inscricoes.findAll()).isEmpty();
    }

    @Test
    void chaveDoAparelhoInvalidaRetorna422() throws Exception {
        mvc.perform(post("/api/push/inscricoes").header("Authorization", "Bearer " + tokenFelipe)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"endpoint\": \"%s\", \"keys\": {\"p256dh\": \"abc\", \"auth\": \"BTBZMqHH6r4Tts7J_aSIgg\"}}"
                                .formatted(APARELHO_1)))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void desinscreverSoApagaADaPropriaConta() throws Exception {
        inscrever(tokenFelipe, APARELHO_1);

        desinscrever(tokenAna, APARELHO_1).andExpect(status().isNoContent());
        assertThat(inscricoes.findAll()).hasSize(1);

        desinscrever(tokenFelipe, APARELHO_1).andExpect(status().isNoContent());
        assertThat(inscricoes.findAll()).isEmpty();
    }

    @Test
    void lembreteChegaNoCelular() throws Exception {
        inscrever(tokenFelipe, APARELHO_1);
        Dose dose = doseDaLosartana();

        notificacoes.notificarDose(TipoNotificacao.LEMBRETE_DOSE, dose, List.of(felipe));
        enviarTudo();

        assertThat(transporte.entregues()).singleElement().satisfies(e -> {
            assertThat(e.endpoint()).isEqualTo(APARELHO_1);
            assertThat(e.payload()).contains("\"title\"", "Losartana 50mg", "\"url\":\"/\"");
        });
        assertThat(repositorio.findAll()).filteredOn(n -> n.getCanal() == CanalNotificacao.PUSH).singleElement()
                .satisfies(n -> assertThat(n.getStatus()).isEqualTo(StatusNotificacao.ENVIADA));
    }

    @Test
    void aparelhoQueSumiuEhApagadoEOsOutrosRecebem() throws Exception {
        inscrever(tokenFelipe, APARELHO_1);
        inscrever(tokenFelipe, APARELHO_2);
        transporte.responder(APARELHO_1, 410);

        notificacoes.notificarDose(TipoNotificacao.LEMBRETE_DOSE, doseDaLosartana(), List.of(felipe));
        enviarTudo();

        assertThat(transporte.entregues()).extracting(TransporteFalso.Entregue::endpoint).containsExactly(APARELHO_2);
        assertThat(inscricoes.findAll()).extracting(InscricaoPush::getEndpoint).containsExactly(APARELHO_2);
        assertThat(repositorio.findAll()).filteredOn(n -> n.getCanal() == CanalNotificacao.PUSH).singleElement()
                .satisfies(n -> assertThat(n.getStatus()).isEqualTo(StatusNotificacao.ENVIADA));
    }

    @Test
    void servicoForaDoArFicaParaTentarDeNovo() throws Exception {
        inscrever(tokenFelipe, APARELHO_1);
        transporte.responder(APARELHO_1, 503);

        notificacoes.notificarDose(TipoNotificacao.LEMBRETE_DOSE, doseDaLosartana(), List.of(felipe));
        enviarTudo();

        assertThat(inscricoes.findAll()).hasSize(1);
        assertThat(repositorio.findAll()).filteredOn(n -> n.getCanal() == CanalNotificacao.PUSH).singleElement()
                .satisfies(n -> assertThat(n.getStatus()).isEqualTo(StatusNotificacao.FALHOU));
    }

    @Test
    void semAparelhoNaoGeraNotificacaoPush() {
        notificacoes.notificarDose(TipoNotificacao.LEMBRETE_DOSE, doseDaLosartana(), List.of(felipe));

        assertThat(repositorio.findAll()).noneMatch(n -> n.getCanal() == CanalNotificacao.PUSH);
    }

    @Test
    void excluirContaApagaAsInscricoes() throws Exception {
        inscrever(tokenFelipe, APARELHO_1);
        String tokenNova = tokens.gerar(cenario.usuario("Nova", "nova@exemplo.com")).accessToken();
        inscrever(tokenNova, APARELHO_2);

        usuarios.excluir(felipe.getId());

        assertThat(inscricoes.findAll()).extracting(InscricaoPush::getEndpoint).containsExactly(APARELHO_2);
    }

    // ---- ajudantes ----------------------------------------------------------------

    private Dose doseDaLosartana() {
        Paciente maria = cenario.paciente("Dona Maria", felipe);
        Medicamento losartana = cenario.medicamento(maria, "Losartana 50mg");
        Posologia p = cenario.horarios(losartana, LocalDate.of(2026, 11, 1), LocalTime.of(8, 0));
        return doses.save(new Dose(p, ZonedDateTime.of(2026, 11, 11, 8, 0, 0, 0,
                ZoneId.of("America/Sao_Paulo")).toInstant()));
    }

    private void enviarTudo() {
        for (UUID id : despacho.pendentes()) {
            despacho.despachar(id);
        }
    }

    private ResultActions inscrever(String token, String endpoint) throws Exception {
        return mvc.perform(post("/api/push/inscricoes").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"endpoint\": \"%s\", \"keys\": {\"p256dh\": \"%s\", \"auth\": \"BTBZMqHH6r4Tts7J_aSIgg\"}}"
                        .formatted(endpoint, P256DH)));
    }

    private ResultActions desinscrever(String token, String endpoint) throws Exception {
        return mvc.perform(delete("/api/push/inscricoes").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"endpoint\": \"%s\"}".formatted(endpoint)));
    }
}
