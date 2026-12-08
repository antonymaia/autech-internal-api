-- =============================================================================
-- Fase 6 - Origem do pagamento (baixa manual ou Mercado Pago)
-- Rodar UMA VEZ no MySQL (banco: autechbd), ANTES de subir a versao nova da API:
-- a API passa a ler PAGAMENTO.ORIGEM e falha nas consultas de pagamento sem a coluna.
-- =============================================================================

-- 1) Por onde o pagamento entrou: MANUAL (colaborador; o PIX cai no Bradesco) ou MERCADO_PAGO (webhook)
ALTER TABLE PAGAMENTO
  ADD COLUMN ORIGEM VARCHAR(20) NULL;

-- 2) Pagamentos antigos. So o webhook cria PIX com fatura ligada ao Mercado Pago, e todo o resto
--    e baixa manual. Ressalva: a fatura cujo cliente gerou o QR Code no portal (MP_ORDER_ID
--    preenchido) e depois pagou no Bradesco fica como MERCADO_PAGO; conferir esses casos se precisar.
--    Nao da para usar so MP_PAYMENT_ID: o webhook da Orders API nao o preenche, so o legado.
--    Pagamento sem fatura ligada fica com ORIGEM NULL (a tela mostra so "PIX").
UPDATE PAGAMENTO p
  JOIN PAGAMENTO_FATURA pf ON pf.PAGAMENTO_ID = p.id
  JOIN FATURAS f ON f.id = pf.FATURA_ID
  LEFT JOIN PAGAMENTO_PIX pix ON pix.id = p.id
SET p.ORIGEM = CASE
    WHEN pix.id IS NOT NULL AND (f.MP_ORDER_ID IS NOT NULL OR f.MP_PAYMENT_ID IS NOT NULL) THEN 'MERCADO_PAGO'
    ELSE 'MANUAL'
  END
WHERE p.ORIGEM IS NULL;
