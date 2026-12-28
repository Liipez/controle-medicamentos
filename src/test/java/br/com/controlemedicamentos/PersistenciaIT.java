package br.com.controlemedicamentos;

import br.com.controlemedicamentos.dose.Dose;
import br.com.controlemedicamentos.dose.DoseRepository;
import br.com.controlemedicamentos.medicamento.Estoque;
import br.com.controlemedicamentos.medicamento.EstoqueRepository;
import br.com.controlemedicamentos.medicamento.Medicamento;
import br.com.controlemedicamentos.medicamento.MedicamentoRepository;
import br.com.controlemedicamentos.medicamento.MovimentacaoEstoque;
import br.com.controlemedicamentos.medicamento.MovimentacaoEstoqueRepository;
import br.com.controlemedicamentos.medicamento.UnidadeMedida;
import br.com.controlemedicamentos.notificacao.CanalNotificacao;
import br.com.controlemedicamentos.notificacao.Notificacao;
import br.com.controlemedicamentos.notificacao.NotificacaoRepository;
import br.com.controlemedicamentos.notificacao.TipoNotificacao;
import br.com.controlemedicamentos.paciente.Paciente;
import br.com.controlemedicamentos.paciente.PacienteRepository;
import br.com.controlemedicamentos.paciente.VinculoCuidado;
import br.com.controlemedicamentos.paciente.VinculoCuidadoRepository;
import br.com.controlemedicamentos.posologia.Posologia;
import br.com.controlemedicamentos.posologia.PosologiaRepository;
import br.com.controlemedicamentos.usuario.Usuario;
import br.com.controlemedicamentos.usuario.UsuarioRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static br.com.controlemedicamentos.compartilhado.Fusos.PADRAO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Mapeamentos JPA + garantias do banco (idempotência, unicidade, criptografia). */
@IntegracaoTest
@Transactional
class PersistenciaIT {

    @Autowired EntityManager em;
    @Autowired JdbcTemplate jdbc;
    @Autowired UsuarioRepository usuarios;
    @Autowired PacienteRepository pacientes;
    @Autowired VinculoCuidadoRepository vinculos;
    @Autowired MedicamentoRepository medicamentos;
    @Autowired EstoqueRepository estoques;
    @Autowired MovimentacaoEstoqueRepository movimentacoes;
    @Autowired PosologiaRepository posologias;
    @Autowired DoseRepository doses;
    @Autowired NotificacaoRepository notificacoes;

    Usuario cuidador;
    Paciente paciente;
    Medicamento losartana;
    Posologia posologia;

    @BeforeEach
    void montarCenario() {
        Instant agora = Instant.now();
        cuidador = usuarios.save(new Usuario("Felipe", "  Felipe@Exemplo.com ", "{bcrypt}hash"));
        paciente = new Paciente("Dona Maria", LocalDate.of(1945, 3, 10));
        paciente.alterarObservacoes("Hipertensa. Alergia a dipirona.");
        paciente = pacientes.save(paciente);
        vinculos.save(VinculoCuidado.responsavel(cuidador, paciente, agora));
        losartana = medicamentos.save(new Medicamento(paciente, "Losartana 50mg", UnidadeMedida.COMPRIMIDO));
        posologia = posologias.save(Posologia.horariosFixos(losartana, BigDecimal.ONE,
                List.of(LocalTime.of(20, 0), LocalTime.of(8, 0)), LocalDate.of(2026, 11, 1), null, PADRAO));
        em.flush();
    }

    @Test
    void emailEhNormalizado() {
        assertThat(usuarios.findByEmail(Usuario.normalizarEmail("FELIPE@exemplo.com"))).isPresent();
    }

    @Test
    void observacoesFicamCifradasNoBancoELegiveisNaEntidade() {
        em.clear();

        byte[] bruto = jdbc.queryForObject("select observacoes_cifradas from paciente where id = ?",
                byte[].class, paciente.getId());
        assertThat(new String(bruto, StandardCharsets.UTF_8)).doesNotContain("dipirona");

        assertThat(pacientes.findById(paciente.getId()).orElseThrow().getObservacoes())
                .isEqualTo("Hipertensa. Alergia a dipirona.");
    }

    @Test
    void cuidadorSoVePacientesComVinculoAtivo() {
        Usuario estranho = usuarios.save(new Usuario("Outro", "outro@exemplo.com", "{bcrypt}hash"));

        assertThat(pacientes.findVisiveisPor(cuidador.getId())).extracting(Paciente::getId).containsExactly(paciente.getId());
        assertThat(pacientes.findVisiveisPor(estranho.getId())).isEmpty();
    }

    @Test
    void horariosFixosSaoPersistidosOrdenados() {
        em.clear();
        Posologia lida = posologias.findById(posologia.getId()).orElseThrow();
        assertThat(lida.getHorarios()).containsExactly(LocalTime.of(8, 0), LocalTime.of(20, 0));
        assertThat(lida.getFusoHorario()).isEqualTo(PADRAO);
    }

    @Test
    void geracaoDeDoseEhIdempotente() {
        Instant oitoDaManha = Instant.parse("2026-11-11T11:00:00Z"); // 08:00 em São Paulo

        int primeira = doses.inserirSeNaoExistir(posologia.getId(), paciente.getId(), oitoDaManha, BigDecimal.ONE);
        int segunda = doses.inserirSeNaoExistir(posologia.getId(), paciente.getId(), oitoDaManha, BigDecimal.ONE);

        assertThat(primeira).isEqualTo(1);
        assertThat(segunda).isZero();
        assertThat(doses.findPendentesAte(oitoDaManha)).hasSize(1);
    }

    @Test
    void notificacaoNaoEhReservadaDuasVezes() {
        Dose dose = doses.save(new Dose(posologia, Instant.parse("2026-11-11T11:00:00Z")));
        String chave = Notificacao.chaveDose(TipoNotificacao.LEMBRETE_DOSE, dose.getId(), cuidador.getId(), CanalNotificacao.EMAIL);

        int primeira = notificacoes.inserirSeNaoExistir(chave, "LEMBRETE_DOSE", "EMAIL", cuidador.getId(), dose.getId(), null);
        int segunda = notificacoes.inserirSeNaoExistir(chave, "LEMBRETE_DOSE", "EMAIL", cuidador.getId(), dose.getId(), null);

        assertThat(primeira).isEqualTo(1);
        assertThat(segunda).isZero();
        assertThat(notificacoes.findByChaveIdempotencia(chave)).isPresent();
    }

    @Test
    void tomarDoseDaBaixaNoEstoqueUmaVezSo() {
        Estoque estoque = estoques.save(new Estoque(losartana));
        movimentacoes.save(MovimentacaoEstoque.entrada(estoque, new BigDecimal("30"), cuidador, "caixa nova"));

        Dose dose = doses.save(new Dose(posologia, Instant.parse("2026-11-11T11:00:00Z")));
        dose.marcarTomada(cuidador, Instant.parse("2026-11-11T11:05:00Z"), Instant.parse("2026-11-11T11:06:00Z"));
        movimentacoes.save(MovimentacaoEstoque.baixaDose(estoque, dose, cuidador));
        em.flush();

        assertThat(estoques.findById(losartana.getId()).orElseThrow().getQuantidade()).isEqualByComparingTo("29");

        // Duplo clique em "tomei": a dose já tomada não aceita ser tomada de novo
        // (e o @Version da dose barra dois cliques ao mesmo tempo).
        assertThatThrownBy(() -> dose.marcarTomada(cuidador, Instant.parse("2026-11-11T11:05:00Z"),
                Instant.parse("2026-11-11T11:07:00Z"))).hasMessageContaining("não pode ser alterada");
    }

    @Test
    void doseDesfeitaPodeDarBaixaDeNovo() {
        Estoque estoque = estoques.save(new Estoque(losartana));
        movimentacoes.save(MovimentacaoEstoque.entrada(estoque, new BigDecimal("30"), cuidador, "caixa nova"));
        Dose dose = doses.save(new Dose(posologia, Instant.parse("2026-11-11T11:00:00Z")));

        movimentacoes.save(MovimentacaoEstoque.baixaDose(estoque, dose, cuidador));
        movimentacoes.save(MovimentacaoEstoque.estornoDose(estoque, dose, cuidador));
        movimentacoes.save(MovimentacaoEstoque.baixaDose(estoque, dose, cuidador));
        em.flush();

        assertThat(estoques.findById(losartana.getId()).orElseThrow().getQuantidade()).isEqualByComparingTo("29");
        assertThat(movimentacoes.temBaixaAtiva(dose.getId())).isTrue();
    }

    @Test
    void bancoBarraSegundoResponsavelAtivo() {
        Usuario outro = usuarios.save(new Usuario("Ana", "ana@exemplo.com", "{bcrypt}hash"));
        vinculos.save(VinculoCuidado.responsavel(outro, paciente, Instant.now()));

        assertThatThrownBy(() -> vinculos.flush())
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uk_vinculo_um_responsavel");
    }
}
