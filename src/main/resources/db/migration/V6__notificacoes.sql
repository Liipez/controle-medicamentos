-- =====================================================================
-- V6: Notificações (outbox + idempotência de envio)
-- =====================================================================
-- Fluxo: o job INSERE a notificação (ON CONFLICT DO NOTHING) e só envia
-- as que conseguiu inserir. Se o processo cair e o job rodar de novo,
-- a chave única impede o reenvio. ShedLock evita duas instâncias rodando
-- o job ao mesmo tempo; esta tabela evita reenvio mesmo assim.
--
-- chave_idempotencia é montada pela aplicação, por exemplo:
--   LEMBRETE_DOSE:{dose_id}:{usuario_id}:{canal}
--   DOSE_PERDIDA:{dose_id}:{usuario_id}:{canal}
--   ESTOQUE_BAIXO:{medicamento_id}:{usuario_id}:{canal}:{data}

CREATE TABLE notificacao (
    id                  UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    chave_idempotencia  VARCHAR(200)  NOT NULL,
    tipo                VARCHAR(20)   NOT NULL,
    canal               VARCHAR(10)   NOT NULL,
    destinatario_id     UUID          NOT NULL REFERENCES usuario (id) ON DELETE CASCADE,
    dose_id             UUID          REFERENCES dose (id) ON DELETE CASCADE,
    medicamento_id      UUID          REFERENCES medicamento (id) ON DELETE CASCADE,
    status              VARCHAR(10)   NOT NULL DEFAULT 'PENDENTE',
    tentativas          SMALLINT      NOT NULL DEFAULT 0,
    ultimo_erro         VARCHAR(500),
    criada_em           TIMESTAMPTZ   NOT NULL DEFAULT now(),
    enviada_em          TIMESTAMPTZ,
    CONSTRAINT uk_notificacao_chave UNIQUE (chave_idempotencia),
    CONSTRAINT ck_notificacao_tipo   CHECK (tipo   IN ('LEMBRETE_DOSE', 'DOSE_PERDIDA', 'ESTOQUE_BAIXO')),
    CONSTRAINT ck_notificacao_canal  CHECK (canal  IN ('EMAIL', 'TELEGRAM', 'PUSH')),
    CONSTRAINT ck_notificacao_status CHECK (status IN ('PENDENTE', 'ENVIADA', 'FALHOU')),
    CONSTRAINT ck_notificacao_referencia CHECK (
        (tipo IN ('LEMBRETE_DOSE', 'DOSE_PERDIDA') AND dose_id IS NOT NULL) OR
        (tipo = 'ESTOQUE_BAIXO' AND medicamento_id IS NOT NULL)
    ),
    CONSTRAINT ck_notificacao_enviada CHECK ((status = 'ENVIADA') = (enviada_em IS NOT NULL))
);

-- Fila de reenvio: pendentes/falhas com poucas tentativas.
CREATE INDEX idx_notificacao_fila ON notificacao (criada_em)
    WHERE status IN ('PENDENTE', 'FALHOU');
