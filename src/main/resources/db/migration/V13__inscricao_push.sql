-- Aparelhos inscritos para receber avisos no celular (Web Push). Uma conta pode ter vários;
-- o mesmo aparelho (endpoint) não repete: passa para a última conta que se inscreveu nele.
CREATE TABLE inscricao_push (
    id          UUID           PRIMARY KEY DEFAULT gen_random_uuid(),
    usuario_id  UUID           NOT NULL REFERENCES usuario (id) ON DELETE CASCADE,
    endpoint    VARCHAR(1000)  NOT NULL,
    p256dh      VARCHAR(200)   NOT NULL,
    auth        VARCHAR(100)   NOT NULL,
    criada_em   TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT uk_inscricao_push_endpoint UNIQUE (endpoint)
);

CREATE INDEX idx_inscricao_push_usuario ON inscricao_push (usuario_id);
