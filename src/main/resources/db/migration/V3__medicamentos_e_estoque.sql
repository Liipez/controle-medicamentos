-- =====================================================================
-- V3: Medicamentos e estoque
-- =====================================================================
-- O medicamento pertence ao paciente (é "a caixa de Losartana da Dona
-- Maria"), não a um catálogo global. A busca na base da Anvisa (etapa 4)
-- só preenche estes campos; codigo_anvisa guarda a referência.

CREATE TABLE medicamento (
    id                  UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    paciente_id         UUID          NOT NULL REFERENCES paciente (id) ON DELETE CASCADE,
    nome                VARCHAR(150)  NOT NULL,
    principio_ativo     VARCHAR(150),
    concentracao        VARCHAR(50),             -- "50 mg", "5 mg/mL"
    forma_farmaceutica  VARCHAR(30),             -- comprimido, solução oral...
    unidade             VARCHAR(20)   NOT NULL,  -- unidade em que dose e estoque são contados
    instrucoes          VARCHAR(500),            -- "tomar em jejum" (transcrição da receita)
    codigo_anvisa       VARCHAR(30),
    ativo               BOOLEAN       NOT NULL DEFAULT TRUE,
    criado_em           TIMESTAMPTZ   NOT NULL DEFAULT now(),
    atualizado_em       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_medicamento_unidade
        CHECK (unidade IN ('COMPRIMIDO', 'CAPSULA', 'ML', 'GOTA', 'APLICACAO', 'SACHE', 'UNIDADE'))
);

CREATE INDEX idx_medicamento_paciente ON medicamento (paciente_id) WHERE ativo;

-- Estoque 1:1 com medicamento. A quantidade é um "saldo" derivado das
-- movimentações; mantê-lo materializado deixa o aviso de estoque barato.
CREATE TABLE estoque (
    medicamento_id      UUID           PRIMARY KEY REFERENCES medicamento (id) ON DELETE CASCADE,
    quantidade          NUMERIC(10, 2) NOT NULL DEFAULT 0,
    dias_para_aviso     SMALLINT       NOT NULL DEFAULT 5,
    versao              BIGINT         NOT NULL DEFAULT 0,   -- @Version (lock otimista)
    atualizado_em       TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT ck_estoque_quantidade CHECK (quantidade >= 0),
    CONSTRAINT ck_estoque_dias_aviso CHECK (dias_para_aviso BETWEEN 1 AND 60)
);

-- Histórico (auditoria) de entradas, baixas e ajustes.
CREATE TABLE movimentacao_estoque (
    id              UUID           PRIMARY KEY DEFAULT gen_random_uuid(),
    medicamento_id  UUID           NOT NULL REFERENCES estoque (medicamento_id) ON DELETE CASCADE,
    tipo            VARCHAR(20)    NOT NULL,
    quantidade      NUMERIC(10, 2) NOT NULL,   -- positiva = entrada, negativa = saída
    dose_id         UUID,                      -- FK adicionada na V5 (tabela dose ainda não existe)
    usuario_id      UUID           REFERENCES usuario (id) ON DELETE SET NULL,
    observacao      VARCHAR(255),
    criado_em       TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT ck_mov_tipo CHECK (tipo IN ('ENTRADA', 'BAIXA_DOSE', 'ESTORNO_DOSE', 'AJUSTE')),
    CONSTRAINT ck_mov_sinal CHECK (
        (tipo = 'ENTRADA'      AND quantidade > 0) OR
        (tipo = 'BAIXA_DOSE'   AND quantidade < 0) OR
        (tipo = 'ESTORNO_DOSE' AND quantidade > 0) OR
        (tipo = 'AJUSTE'       AND quantidade <> 0)
    ),
    -- Só baixa/estorno referenciam dose. A FK é SET NULL (V5): se a dose for
    -- apagada, o histórico de estoque continua de pé.
    CONSTRAINT ck_mov_dose CHECK (dose_id IS NULL OR tipo IN ('BAIXA_DOSE', 'ESTORNO_DOSE'))
);

CREATE INDEX idx_mov_estoque_medicamento ON movimentacao_estoque (medicamento_id, criado_em DESC);
