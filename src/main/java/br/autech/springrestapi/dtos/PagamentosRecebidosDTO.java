package br.autech.springrestapi.dtos;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.List;

/** Pagamentos recebidos no período, do mais recente para o mais antigo, com a soma dos valores. */
@Getter
@AllArgsConstructor
public class PagamentosRecebidosDTO {
    private final BigDecimal total;
    private final List<PagamentoRecebidoDTO> pagamentos;
}
