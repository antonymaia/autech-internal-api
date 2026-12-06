package br.autech.springrestapi.dtos;

import br.autech.springrestapi.model.Pagamento;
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
    /** Descrição do TipoPagamento; null se o pagamento não tiver subtipo. */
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
        TipoPagamento tipo = TipoPagamento.de(pagamento);
        this.forma = tipo == null ? null : tipo.getDescricao();
        this.faturaId = faturaId;
        this.vencimentoFatura = vencimentoFatura;
        this.cnpjCpf = cnpjCpf;
        this.nomeCliente = nomeCliente;
    }
}
