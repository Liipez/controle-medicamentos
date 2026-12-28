-- Um paciente tem no máximo um "próprio paciente" convidado ou ativo:
-- é a conta dele mesmo (paciente.usuario_id), que também é única.
CREATE UNIQUE INDEX uk_vinculo_proprio_paciente
    ON vinculo_cuidado (paciente_id)
    WHERE papel = 'PROPRIO_PACIENTE' AND status IN ('PENDENTE', 'ATIVO');
