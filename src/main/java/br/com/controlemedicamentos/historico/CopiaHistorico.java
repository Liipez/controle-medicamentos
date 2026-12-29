package br.com.controlemedicamentos.historico;

/**
 * Copia para o histórico o que já estava no banco antes dele existir: doses marcadas ou não
 * marcadas, compras e correções de estoque, remédios e receitas cadastrados. Roda na migration
 * V15. Cada linha copiada leva o id de origem, então rodar de novo não duplica nada.
 */
public final class CopiaHistorico {

    private static final String NOME_REMEDIO = "m.nome || COALESCE(' ' || NULLIF(m.concentracao, ''), '')";

    public static final String SQL = """
            INSERT INTO evento_paciente (paciente_id, tipo, quando, autor_id, medicamento, quantidade, unidade, hora, texto, origem_id)
            SELECT d.paciente_id,
                   CASE d.status WHEN 'TOMADA' THEN 'DOSE_TOMADA' ELSE 'DOSE_PULADA' END,
                   d.registrada_em, d.registrada_por, %1$s, d.quantidade, m.unidade, d.agendada_para,
                   CASE WHEN d.status = 'PULADA' THEN d.observacao
                        WHEN abs(extract(epoch FROM (d.tomada_em - d.registrada_em))) > 60
                            THEN 'tomou às ' || to_char(d.tomada_em AT TIME ZONE p.fuso_horario, 'HH24:MI')
                   END,
                   d.id
            FROM dose d
            JOIN posologia po ON po.id = d.posologia_id
            JOIN medicamento m ON m.id = po.medicamento_id
            JOIN paciente p ON p.id = d.paciente_id
            WHERE d.status IN ('TOMADA', 'PULADA') AND d.registrada_em IS NOT NULL
            ON CONFLICT DO NOTHING;

            INSERT INTO evento_paciente (paciente_id, tipo, quando, autor_id, medicamento, quantidade, unidade, hora, texto, origem_id)
            SELECT d.paciente_id, 'DOSE_PERDIDA',
                   d.agendada_para + po.tolerancia_minutos * INTERVAL '1 minute',
                   NULL, %1$s, d.quantidade, m.unidade, d.agendada_para, NULL, d.id
            FROM dose d
            JOIN posologia po ON po.id = d.posologia_id
            JOIN medicamento m ON m.id = po.medicamento_id
            WHERE d.status = 'PERDIDA'
            ON CONFLICT DO NOTHING;

            WITH mov AS (
                SELECT mv.*, SUM(mv.quantidade) OVER (PARTITION BY mv.medicamento_id ORDER BY mv.criado_em, mv.id) AS saldo
                FROM movimentacao_estoque mv
            )
            INSERT INTO evento_paciente (paciente_id, tipo, quando, autor_id, medicamento, quantidade, unidade, hora, texto, origem_id)
            SELECT m.paciente_id,
                   CASE mov.tipo WHEN 'ENTRADA' THEN 'ESTOQUE_ENTRADA' ELSE 'ESTOQUE_AJUSTE' END,
                   mov.criado_em, mov.usuario_id, %1$s,
                   CASE mov.tipo WHEN 'ENTRADA' THEN mov.quantidade ELSE mov.saldo END,
                   m.unidade, NULL, NULL, mov.id
            FROM mov
            JOIN medicamento m ON m.id = mov.medicamento_id
            WHERE mov.tipo IN ('ENTRADA', 'AJUSTE')
            ON CONFLICT DO NOTHING;

            INSERT INTO evento_paciente (paciente_id, tipo, quando, autor_id, medicamento, origem_id)
            SELECT m.paciente_id, 'REMEDIO_CADASTRADO', m.criado_em, NULL, %1$s, m.id
            FROM medicamento m
            ON CONFLICT DO NOTHING;

            INSERT INTO evento_paciente (paciente_id, tipo, quando, autor_id, medicamento, texto, origem_id)
            SELECT m.paciente_id, 'RECEITA_CADASTRADA', po.criado_em, NULL, %1$s,
                   CASE po.tipo
                       WHEN 'INTERVALO' THEN 'de ' || po.intervalo_horas || ' em ' || po.intervalo_horas || ' horas'
                       ELSE regexp_replace(
                               (SELECT string_agg(to_char(h.horario, 'HH24:MI'), ', ' ORDER BY h.horario)
                                FROM posologia_horario h WHERE h.posologia_id = po.id),
                               ', ([^,]*)$', ' e \\1')
                   END,
                   po.id
            FROM posologia po
            JOIN medicamento m ON m.id = po.medicamento_id
            ON CONFLICT DO NOTHING;
            """.formatted(NOME_REMEDIO);

    private CopiaHistorico() {
    }
}
