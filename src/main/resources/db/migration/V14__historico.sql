-- Histórico do paciente: um evento por ação (quem fez o quê e quando).
-- Guarda um "retrato" do que precisa aparecer (nome do remédio, quantidade,
-- horários), para renomear ou parar o remédio não mudar o passado.
CREATE TABLE evento_paciente (
    id           UUID           PRIMARY KEY DEFAULT gen_random_uuid(),
    paciente_id  UUID           NOT NULL REFERENCES paciente (id) ON DELETE CASCADE,
    tipo         VARCHAR(30)    NOT NULL,
    quando       TIMESTAMPTZ    NOT NULL,
    autor_id     UUID           REFERENCES usuario (id) ON DELETE SET NULL,  -- nulo = sistema ou conta apagada
    medicamento  VARCHAR(210),
    quantidade   NUMERIC(10, 2),
    unidade      VARCHAR(20),
    hora         TIMESTAMPTZ,                -- horário da dose, quando o evento é de uma dose
    texto        VARCHAR(300),               -- motivo, horários da receita, quem entrou/saiu
    -- Só a cópia do passado (V15) preenche: o id da linha de origem, para nunca copiar duas vezes.
    origem_id    UUID
);

CREATE INDEX idx_evento_paciente_quando ON evento_paciente (paciente_id, quando DESC, id DESC);

CREATE UNIQUE INDEX uk_evento_origem ON evento_paciente (tipo, origem_id) WHERE origem_id IS NOT NULL;
