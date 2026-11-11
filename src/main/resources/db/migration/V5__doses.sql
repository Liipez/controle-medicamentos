-- =====================================================================
-- V5: Doses (instâncias concretas geradas a partir da posologia)
-- =====================================================================
-- Ciclo de vida:
--   PENDENTE --(usuário)--> TOMADA | PULADA
--   PENDENTE --(job, após tolerância)--> PERDIDA
-- PERDIDA nunca é marcada pelo usuário; mas ele pode registrar depois que
-- tomou atrasado (PERDIDA -> TOMADA), o que a aplicação permite.

CREATE TABLE dose (
    id               UUID           PRIMARY KEY DEFAULT gen_random_uuid(),
    posologia_id     UUID           NOT NULL REFERENCES posologia (id) ON DELETE CASCADE,
    -- Desnormalizado de posologia -> medicamento -> paciente: a checagem de
    -- autorização e o painel de adesão filtram por paciente sem 3 joins.
    paciente_id      UUID           NOT NULL REFERENCES paciente (id) ON DELETE CASCADE,
    agendada_para    TIMESTAMPTZ    NOT NULL,   -- Instant (UTC) calculado da regra local
    quantidade       NUMERIC(8, 2)  NOT NULL,   -- copiada da posologia no momento da geração
    status           VARCHAR(10)    NOT NULL DEFAULT 'PENDENTE',
    registrada_em    TIMESTAMPTZ,               -- quando o usuário marcou
    tomada_em        TIMESTAMPTZ,               -- quando de fato tomou (pode ser antes de registrar)
    registrada_por   UUID           REFERENCES usuario (id) ON DELETE SET NULL,
    observacao       VARCHAR(255),
    versao           BIGINT         NOT NULL DEFAULT 0,   -- @Version: usuário x job ao mesmo tempo
    criado_em        TIMESTAMPTZ    NOT NULL DEFAULT now(),
    atualizado_em    TIMESTAMPTZ    NOT NULL DEFAULT now(),
    -- Geração idempotente: rodar o job duas vezes não duplica dose.
    -- O gerador usa INSERT ... ON CONFLICT DO NOTHING.
    CONSTRAINT uk_dose_posologia_horario UNIQUE (posologia_id, agendada_para),
    CONSTRAINT ck_dose_status CHECK (status IN ('PENDENTE', 'TOMADA', 'PULADA', 'PERDIDA')),
    CONSTRAINT ck_dose_quantidade CHECK (quantidade > 0),
    CONSTRAINT ck_dose_registro CHECK (
        (status IN ('PENDENTE', 'PERDIDA')) OR registrada_em IS NOT NULL
    ),
    CONSTRAINT ck_dose_tomada_em CHECK ((status = 'TOMADA') = (tomada_em IS NOT NULL))
);

-- Job de lembretes e de "dose perdida": varre só as pendentes por horário.
CREATE INDEX idx_dose_pendente_horario ON dose (agendada_para) WHERE status = 'PENDENTE';

-- Histórico / painel de adesão por paciente e período.
CREATE INDEX idx_dose_paciente_horario ON dose (paciente_id, agendada_para);

-- Agora que dose existe: FK da movimentação de estoque.
-- Unique em (dose_id, tipo): a mesma dose não dá baixa duas vezes
-- (duplo clique em "tomei", retry de requisição...).
ALTER TABLE movimentacao_estoque
    ADD CONSTRAINT fk_mov_dose FOREIGN KEY (dose_id) REFERENCES dose (id) ON DELETE SET NULL;

CREATE UNIQUE INDEX uk_mov_baixa_por_dose
    ON movimentacao_estoque (dose_id)
    WHERE tipo = 'BAIXA_DOSE';
