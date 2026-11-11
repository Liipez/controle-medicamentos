-- =====================================================================
-- V4: Posologia (a REGRA que gera as doses)
-- =====================================================================
-- Dois tipos:
--   INTERVALO       "a cada 8 horas, começando às 06:00"
--   HORARIOS_FIXOS  "às 08:00 e às 20:00"  (horários em posologia_horario)
--
-- A regra guarda horário LOCAL (TIME) + fuso, nunca um instante UTC:
-- "8h" deve continuar sendo 8h no relógio do paciente.
-- data_fim NULL = uso contínuo. Por isso as doses são geradas numa janela
-- deslizante (ex.: próximos 7 dias) e doses_geradas_ate marca até onde
-- o job já gerou.

CREATE TABLE posologia (
    id                   UUID           PRIMARY KEY DEFAULT gen_random_uuid(),
    medicamento_id       UUID           NOT NULL REFERENCES medicamento (id) ON DELETE CASCADE,
    tipo                 VARCHAR(20)    NOT NULL,
    quantidade_por_dose  NUMERIC(8, 2)  NOT NULL,   -- na unidade do medicamento
    intervalo_horas      SMALLINT,                  -- só INTERVALO
    horario_inicio       TIME,                      -- só INTERVALO: âncora da 1ª dose
    data_inicio          DATE           NOT NULL,
    data_fim             DATE,                      -- NULL = uso contínuo
    fuso_horario         VARCHAR(50)    NOT NULL DEFAULT 'America/Sao_Paulo',
    tolerancia_minutos   SMALLINT       NOT NULL DEFAULT 30,  -- após isso, dose vira PERDIDA
    ativa                BOOLEAN        NOT NULL DEFAULT TRUE,
    doses_geradas_ate    TIMESTAMPTZ,               -- watermark da janela deslizante
    criado_em            TIMESTAMPTZ    NOT NULL DEFAULT now(),
    atualizado_em        TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT ck_posologia_tipo       CHECK (tipo IN ('INTERVALO', 'HORARIOS_FIXOS')),
    CONSTRAINT ck_posologia_quantidade CHECK (quantidade_por_dose > 0),
    CONSTRAINT ck_posologia_datas      CHECK (data_fim IS NULL OR data_fim >= data_inicio),
    CONSTRAINT ck_posologia_tolerancia CHECK (tolerancia_minutos BETWEEN 5 AND 720),
    -- INTERVALO exige intervalo + horário de início; HORARIOS_FIXOS não os usa.
    CONSTRAINT ck_posologia_intervalo CHECK (
        (tipo = 'INTERVALO'      AND intervalo_horas BETWEEN 1 AND 168 AND horario_inicio IS NOT NULL) OR
        (tipo = 'HORARIOS_FIXOS' AND intervalo_horas IS NULL          AND horario_inicio IS NULL)
    )
);

-- Usado pelo job que estende a janela de doses.
CREATE INDEX idx_posologia_ativa_janela ON posologia (doses_geradas_ate) WHERE ativa;
CREATE INDEX idx_posologia_medicamento  ON posologia (medicamento_id);

CREATE TABLE posologia_horario (
    posologia_id  UUID NOT NULL REFERENCES posologia (id) ON DELETE CASCADE,
    horario       TIME NOT NULL,
    PRIMARY KEY (posologia_id, horario)
);
