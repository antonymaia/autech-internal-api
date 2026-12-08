package br.autech.springrestapi.model.enums;

/** Por onde o pagamento entrou. Gravado em PAGAMENTO.ORIGEM (fase6.sql). */
public enum OrigemPagamento {
    /** Webhook do Mercado Pago confirmou o PIX. */
    MERCADO_PAGO,
    /** Pagamento informado por um colaborador em POST /faturas/{id}/pagamento; o PIX cai na conta do Bradesco. */
    MANUAL
}
