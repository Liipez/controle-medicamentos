package br.com.controlemedicamentos.historico;

import br.com.controlemedicamentos.IntegracaoTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** A cópia do passado (V15): o que já estava no banco vira evento, uma vez só. */
@IntegracaoTest
@Transactional
class CopiaHistoricoIT {

    @Autowired JdbcTemplate jdbc;

    UUID usuario = UUID.randomUUID();
    UUID paciente = UUID.randomUUID();
    UUID remedio = UUID.randomUUID();
    UUID receita = UUID.randomUUID();
    UUID tomada = UUID.randomUUID();
    UUID pulada = UUID.randomUUID();
    UUID perdida = UUID.randomUUID();
    UUID pendente = UUID.randomUUID();

    static final Instant OITO = Instant.parse("2026-12-20T11:00:00Z");

    @BeforeEach
    void setUp() {
        jdbc.update("""
                INSERT INTO usuario (id, nome, email, senha_hash)
                VALUES (?, 'Ana', 'ana-copia@exemplo.com', 'x')""", usuario);
        jdbc.update("INSERT INTO paciente (id, nome) VALUES (?, 'Dona Maria')", paciente);
        jdbc.update("""
                INSERT INTO medicamento (id, paciente_id, nome, concentracao, unidade, criado_em)
                VALUES (?, ?, 'Losartana', '50 mg', 'COMPRIMIDO', ?)""", remedio, paciente, ts("2026-12-01T12:00:00Z"));
        jdbc.update("INSERT INTO estoque (medicamento_id, quantidade) VALUES (?, 20)", remedio);
        jdbc.update("""
                INSERT INTO posologia (id, medicamento_id, tipo, quantidade_por_dose, data_inicio, tolerancia_minutos, criado_em)
                VALUES (?, ?, 'HORARIOS_FIXOS', 1, DATE '2026-12-01', 30, ?)""", receita, remedio, ts("2026-12-01T12:05:00Z"));
        jdbc.update("INSERT INTO posologia_horario (posologia_id, horario) VALUES (?, TIME '20:00'), (?, TIME '08:00')",
                receita, receita);
        dose(tomada, OITO, "TOMADA", ts("2026-12-20T11:05:00Z"), "2026-12-20T11:05:00Z", null);
        dose(pulada, OITO.plusSeconds(86400), "PULADA", ts("2026-12-21T11:10:00Z"), null, "enjoo");
        dose(perdida, OITO.plusSeconds(2 * 86400), "PERDIDA", null, null, null);
        dose(pendente, OITO.plusSeconds(3 * 86400), "PENDENTE", null, null, null);
        movimentacao("ENTRADA", 30, null, "2026-12-02T12:00:00Z");
        movimentacao("AJUSTE", -10, null, "2026-12-03T12:00:00Z");
        movimentacao("BAIXA_DOSE", -1, tomada, "2026-12-20T11:05:00Z");
    }

    @Test
    void copiaDosesCompradasAjustesRemediosEReceitas() {
        jdbc.execute(CopiaHistorico.SQL);

        List<Map<String, Object>> eventos = eventos();
        assertThat(eventos).extracting(e -> e.get("tipo")).containsExactlyInAnyOrder(
                "DOSE_TOMADA", "DOSE_PULADA", "DOSE_PERDIDA", "ESTOQUE_ENTRADA", "ESTOQUE_AJUSTE",
                "REMEDIO_CADASTRADO", "RECEITA_CADASTRADA");

        Map<String, Object> t = doTipo(eventos, "DOSE_TOMADA");
        assertThat(t.get("autor_id")).isEqualTo(usuario);
        assertThat(((Timestamp) t.get("quando")).toInstant()).isEqualTo(Instant.parse("2026-12-20T11:05:00Z"));
        assertThat(t.get("medicamento")).isEqualTo("Losartana 50 mg");
        assertThat(doTipo(eventos, "DOSE_PULADA").get("texto")).isEqualTo("enjoo");
        Map<String, Object> p = doTipo(eventos, "DOSE_PERDIDA");
        assertThat(p.get("autor_id")).isNull();
        assertThat(((Timestamp) p.get("quando")).toInstant()).isEqualTo(OITO.plusSeconds(2 * 86400 + 30 * 60));
        assertThat(doTipo(eventos, "ESTOQUE_AJUSTE").get("quantidade").toString()).isEqualTo("20.00");
        assertThat(doTipo(eventos, "RECEITA_CADASTRADA").get("texto")).isEqualTo("08:00 e 20:00");
        assertThat(doTipo(eventos, "REMEDIO_CADASTRADO").get("autor_id")).isNull();
    }

    @Test
    void receitaDeIntervaloViraDeXEmXHoras() {
        jdbc.update("DELETE FROM posologia_horario WHERE posologia_id = ?", receita);
        jdbc.update("""
                UPDATE posologia SET tipo = 'INTERVALO', intervalo_horas = 8, horario_inicio = TIME '06:00'
                WHERE id = ?""", receita);

        jdbc.execute(CopiaHistorico.SQL);

        assertThat(doTipo(eventos(), "RECEITA_CADASTRADA").get("texto")).isEqualTo("de 8 em 8 horas");
    }

    @Test
    void rodarDuasVezesNaoDuplica() {
        jdbc.execute(CopiaHistorico.SQL);
        jdbc.execute(CopiaHistorico.SQL);

        assertThat(eventos()).hasSize(7);
    }

    private List<Map<String, Object>> eventos() {
        return jdbc.queryForList("SELECT * FROM evento_paciente WHERE paciente_id = ?", paciente);
    }

    private static Map<String, Object> doTipo(List<Map<String, Object>> eventos, String tipo) {
        return eventos.stream().filter(e -> tipo.equals(e.get("tipo"))).findFirst().orElseThrow();
    }

    private void dose(UUID id, Instant agendada, String status, Timestamp registradaEm, String tomadaEm, String obs) {
        jdbc.update("""
                INSERT INTO dose (id, posologia_id, paciente_id, agendada_para, quantidade, status,
                                  registrada_em, tomada_em, registrada_por, observacao)
                VALUES (?, ?, ?, ?, 1, ?, ?, ?, ?, ?)""",
                id, receita, paciente, Timestamp.from(agendada), status, registradaEm,
                tomadaEm == null ? null : ts(tomadaEm), registradaEm == null ? null : usuario, obs);
    }

    private void movimentacao(String tipo, int qtd, UUID dose, String quando) {
        jdbc.update("""
                INSERT INTO movimentacao_estoque (medicamento_id, tipo, quantidade, dose_id, usuario_id, criado_em)
                VALUES (?, ?, ?, ?, ?, ?)""", remedio, tipo, qtd, dose, usuario, ts(quando));
    }

    private static Timestamp ts(String instante) {
        return Timestamp.from(Instant.parse(instante));
    }
}
