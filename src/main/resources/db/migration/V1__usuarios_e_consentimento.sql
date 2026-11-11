-- =====================================================================
-- V1: Usuários e consentimento (LGPD)
-- =====================================================================
-- IDs são UUID para não expor IDs sequenciais na API (dificulta IDOR:
-- trocar /pacientes/41 por /pacientes/42). gen_random_uuid() é nativo
-- no PostgreSQL 13+.

CREATE TABLE usuario (
    id                UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    nome              VARCHAR(120) NOT NULL,
    email             VARCHAR(254) NOT NULL,
    senha_hash        VARCHAR(100) NOT NULL,          -- BCrypt/Argon2, nunca a senha
    telefone          VARCHAR(20),
    telegram_chat_id  VARCHAR(50),                    -- preenchido ao vincular o bot (etapa 2/4)
    fuso_horario      VARCHAR(50)  NOT NULL DEFAULT 'America/Sao_Paulo',
    ativo             BOOLEAN      NOT NULL DEFAULT TRUE,
    criado_em         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    atualizado_em     TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- E-mail único sem diferenciar maiúsculas ("Ana@x.com" = "ana@x.com").
CREATE UNIQUE INDEX uk_usuario_email ON usuario (lower(email));

-- Registro de consentimento: dado de saúde é dado sensível (LGPD art. 11).
-- Guardamos QUAL versão do termo foi aceita e QUANDO, e a revogação.
CREATE TABLE consentimento (
    id            UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    usuario_id    UUID         NOT NULL REFERENCES usuario (id) ON DELETE CASCADE,
    tipo          VARCHAR(40)  NOT NULL,   -- TERMOS_DE_USO, TRATAMENTO_DADOS_SAUDE
    versao_termo  VARCHAR(20)  NOT NULL,
    aceito_em     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    revogado_em   TIMESTAMPTZ,
    CONSTRAINT ck_consentimento_tipo
        CHECK (tipo IN ('TERMOS_DE_USO', 'TRATAMENTO_DADOS_SAUDE')),
    CONSTRAINT ck_consentimento_revogacao
        CHECK (revogado_em IS NULL OR revogado_em >= aceito_em)
);

CREATE INDEX idx_consentimento_usuario ON consentimento (usuario_id);
