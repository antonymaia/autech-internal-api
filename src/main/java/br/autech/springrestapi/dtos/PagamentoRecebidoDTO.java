package br.autech.springrestapi.dtos;

import br.autech.springrestapi.model.Pagamento;
import br.autech.springrestapi.model.enums.OrigemPagamento;
import br.autech.springrestapi.model.enums.TipoPagamento;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Pagamento de fatura recebido (GET /pagamento/recebidos). dataHora é a do registro do pagamento no sistema. */
@Getter
public class PagamentoRecebidoDTO {
    private final Long id;
    private final LocalDateTime dataHora;
    private final BigDecimal valor;
    /** Descrição do TipoPagamento (o PIX com a conta: Bradesco ou Mercado Pago); null se não tiver subtipo. */
    private final String forma;
    private final Long faturaId;
    private final LocalDate vencimentoFatura;
    private final String cnpjCpf;
    private final String nomeCliente;

    /** Usado pela consulta JPQL em PagamentoFaturaRepository. */
    public PagamentoRecebidoDTO(Pagamento pagamento, Long faturaId, LocalDate vencimentoFatura, String cnpjCpf, String nomeCliente) {
        this.id = pagamento.getId();
        this.dataHora = pagamento.getCreatedAt();
        this.valor = pagamento.getValorPagamento();
        this.forma = descreverForma(pagamento);
        this.faturaId = faturaId;
        this.vencimentoFatura = vencimentoFatura;
        this.cnpjCpf = cnpjCpf;
        this.nomeCliente = nomeCliente;
    }

    /** O PIX diz a conta onde caiu: a baixa manual é o PIX do Bradesco; o webhook, o do Mercado Pago. */
    private static String descreverForma(Pagamento pagamento) {
        TipoPagamento tipo = TipoPagamento.de(pagamento);
        if (tipo == null) return null;
        if (tipo == TipoPagamento.PIX && pagamento.getOrigem() != null) {
            return pagamento.getOrigem() == OrigemPagamento.MANUAL ? "Pix - Bradesco" : "Pix - Mercado Livre";
        }
        return tipo.getDescricao();
    }
}
