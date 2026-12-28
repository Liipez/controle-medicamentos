-- =====================================================================
-- V8: Desfazer dose
-- =====================================================================
-- Uma dose marcada sem querer pode ser desfeita (estorno no estoque) e
-- marcada de novo (baixa nova). Por isso a mesma dose pode ter mais de uma
-- baixa ao longo do tempo. A regra "no máximo uma baixa ativa por dose"
-- passa a ser do serviço (baixas - estornos), protegida pelo @Version da dose.
DROP INDEX uk_mov_baixa_por_dose;
