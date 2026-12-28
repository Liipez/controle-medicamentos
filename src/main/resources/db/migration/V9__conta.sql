-- =====================================================================
-- V9: Minha conta
-- =====================================================================
-- Quando a senha muda, os tokens emitidos antes deixam de valer
-- (ex.: um celular perdido que ficou logado).
ALTER TABLE usuario ADD COLUMN senha_alterada_em TIMESTAMPTZ;
