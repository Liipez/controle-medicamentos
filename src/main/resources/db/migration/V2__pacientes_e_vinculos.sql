-- =====================================================================
-- V2: Pacientes e vínculos de cuidado
-- =====================================================================
-- Paciente é separado de Usuario: o idoso pode não ter login.
-- Se ele tiver conta, usuario_id aponta para ela (no máximo um paciente
-- por usuário).

CREATE TABLE paciente (
    id               UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    usuario_id       UUID         UNIQUE REFERENCES usuario (id) ON DELETE SET NULL,
    nome             VARCHAR(120) NOT NULL,
    data_nascimento  DATE,
    fuso_horario     VARCHAR(50)  NOT NULL DEFAULT 'America/Sao_Paulo',
    -- Observações clínicas: criptografadas na aplicação (AttributeConverter
    -- com AES-GCM), por isso BYTEA e não TEXT.
    observacoes_cifradas BYTEA,
    criado_em        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    atualizado_em    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Liga um usuário (cuidador/familiar) a um paciente, com permissões.
-- É a base da autorização: toda consulta a dados de paciente passa por aqui.
CREATE TABLE vinculo_cuidado (
    id                    UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    usuario_id            UUID        NOT NULL REFERENCES usuario (id)  ON DELETE CASCADE,
    paciente_id           UUID        NOT NULL REFERENCES paciente (id) ON DELETE CASCADE,
    papel                 VARCHAR(20) NOT NULL,
    status                VARCHAR(20) NOT NULL DEFAULT 'PENDENTE',
    pode_editar           BOOLEAN     NOT NULL DEFAULT FALSE,  -- medicamentos, posologia, estoque
    pode_registrar_dose   BOOLEAN     NOT NULL DEFAULT TRUE,
    recebe_alertas        BOOLEAN     NOT NULL DEFAULT TRUE,   -- dose perdida, estoque baixo
    convidado_por         UUID        REFERENCES usuario (id) ON DELETE SET NULL,
    criado_em             TIMESTAMPTZ NOT NULL DEFAULT now(),
    aceito_em             TIMESTAMPTZ,
    revogado_em           TIMESTAMPTZ,
    CONSTRAINT uk_vinculo_usuario_paciente UNIQUE (usuario_id, paciente_id),
    CONSTRAINT ck_vinculo_papel  CHECK (papel  IN ('RESPONSAVEL', 'CUIDADOR', 'FAMILIAR', 'PROPRIO_PACIENTE')),
    CONSTRAINT ck_vinculo_status CHECK (status IN ('PENDENTE', 'ATIVO', 'REVOGADO')),
    -- O responsável sempre pode editar.
    CONSTRAINT ck_vinculo_responsavel_edita CHECK (papel <> 'RESPONSAVEL' OR pode_editar)
);

-- Cada paciente tem no máximo UM responsável ativo.
CREATE UNIQUE INDEX uk_vinculo_um_responsavel
    ON vinculo_cuidado (paciente_id)
    WHERE papel = 'RESPONSAVEL' AND status = 'ATIVO';

-- "Quais pacientes este usuário pode ver?" (consulta mais frequente)
CREATE INDEX idx_vinculo_usuario_ativo
    ON vinculo_cuidado (usuario_id)
    WHERE status = 'ATIVO';

-- "Quem deve ser alertado sobre este paciente?"
CREATE INDEX idx_vinculo_paciente_alertas
    ON vinculo_cuidado (paciente_id)
    WHERE status = 'ATIVO' AND recebe_alertas;
