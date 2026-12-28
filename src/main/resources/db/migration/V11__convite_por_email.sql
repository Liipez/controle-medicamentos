-- =====================================================================
-- V11: Convite para quem ainda não tem conta
-- =====================================================================
-- O convite fica guardado pelo e-mail (sem usuário). Quando a pessoa
-- cria a conta com esse e-mail, o convite passa para a conta nova.
ALTER TABLE vinculo_cuidado ALTER COLUMN usuario_id DROP NOT NULL;
ALTER TABLE vinculo_cuidado ADD COLUMN email_convidado VARCHAR(254);
ALTER TABLE vinculo_cuidado ADD CONSTRAINT ck_vinculo_usuario_ou_email
    CHECK (usuario_id IS NOT NULL OR email_convidado IS NOT NULL);

-- No máximo um convite pendente por e-mail e paciente.
CREATE UNIQUE INDEX uk_vinculo_convite_email
    ON vinculo_cuidado (paciente_id, email_convidado)
    WHERE status = 'PENDENTE' AND usuario_id IS NULL;

-- "Esta pessoa que acabou de se cadastrar tinha convites?"
CREATE INDEX idx_vinculo_convite_email
    ON vinculo_cuidado (email_convidado)
    WHERE status = 'PENDENTE' AND usuario_id IS NULL;
