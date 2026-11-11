-- =====================================================================
-- V7: Tabela exigida pelo ShedLock (JdbcTemplateLockProvider)
-- =====================================================================
-- Garante que cada @Scheduled rode em só uma instância por vez.
-- Use .usingDbTime() no provider para usar o relógio do banco.

CREATE TABLE shedlock (
    name        VARCHAR(64)  PRIMARY KEY,
    lock_until  TIMESTAMPTZ  NOT NULL,
    locked_at   TIMESTAMPTZ  NOT NULL,
    locked_by   VARCHAR(255) NOT NULL
);
