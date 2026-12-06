package br.autech.springrestapi.model.enums;

import br.autech.springrestapi.model.Pagamento;
import br.autech.springrestapi.model.PagamentoBoleto;
import br.autech.springrestapi.model.PagamentoCartaoCredito;
import br.autech.springrestapi.model.PagamentoCartaoDebito;
import br.autech.springrestapi.model.PagamentoDinheiro;
import br.autech.springrestapi.model.PagamentoPix;
import org.hibernate.Hibernate;

import java.util.Map;

public enum TipoPagamento {
    PIX("pix", "PIX"),
    DINHEIRO("dinheiro", "Dinheiro"),
    CARTAO_CREDITO("cartaoCredito", "Cartão de Crédito"),
    CARTAO_DEBITO("cartaoDebito", "Cartão de Débito"),
    BOLETO("boleto", "Boleto");

    /** Subclasse de Pagamento de cada tipo. Ao criar uma subclasse nova, incluir aqui. */
    private static final Map<Class<?>, TipoPagamento> POR_CLASSE = Map.of(
            PagamentoPix.class, PIX,
            PagamentoDinheiro.class, DINHEIRO,
            PagamentoCartaoCredito.class, CARTAO_CREDITO,
            PagamentoCartaoDebito.class, CARTAO_DEBITO,
            PagamentoBoleto.class, BOLETO);

    private final String codigo;
    private final String descricao;

    TipoPagamento(String codigo, String descricao) {
        this.codigo = codigo;
        this.descricao = descricao;
    }

    public String getCodigo() {
        return codigo;
    }

    public String getDescricao() {
        return descricao;
    }

    /** Tipo pela subclasse do pagamento; null se ele não tiver subclasse. */
    public static TipoPagamento de(Pagamento pagamento) {
        return POR_CLASSE.get(Hibernate.getClass(pagamento));
    }
}
