-- =====================================================================
-- V10: Esqueci minha senha
-- =====================================================================
-- Um link por e-mail, de uso único, que vale 1 hora. Só o hash (SHA-256)
-- do token fica guardado: quem ler o banco não consegue usar o link.
CREATE TABLE redefinicao_senha (
    id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    usuario_id  UUID         NOT NULL REFERENCES usuario (id) ON DELETE CASCADE,
    token_hash  VARCHAR(64)  NOT NULL UNIQUE,
    expira_em   TIMESTAMPTZ  NOT NULL,
    usado_em    TIMESTAMPTZ,
    criado_em   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_redefinicao_usuario_aberta ON redefinicao_senha (usuario_id) WHERE usado_em IS NULL;
