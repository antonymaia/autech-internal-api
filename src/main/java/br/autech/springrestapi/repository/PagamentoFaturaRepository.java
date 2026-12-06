package br.autech.springrestapi.repository;

import br.autech.springrestapi.dtos.PagamentoRecebidoDTO;
import br.autech.springrestapi.model.PagamentoFatura;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface PagamentoFaturaRepository extends JpaRepository<PagamentoFatura, Long> {
    @Query("SELECT COALESCE(SUM(pf.id.pagamento.valorPagamento), 0) FROM PAGAMENTO_FATURA pf "
        + "WHERE pf.id.pagamento.createdAt >= :inicio AND pf.id.pagamento.createdAt < :fim")
    BigDecimal somarPagamentosEntre(@Param("inicio") LocalDateTime inicio, @Param("fim") LocalDateTime fim);

    /** Mesmo critério de somarPagamentosEntre: data do registro do pagamento, do mais recente para o mais antigo. */
    @Query("SELECT new br.autech.springrestapi.dtos.PagamentoRecebidoDTO(p, f.id, f.dataVencimento, c.cnpjCpf, c.nome) "
        + "FROM PAGAMENTO_FATURA pf JOIN pf.id.pagamento p JOIN pf.id.fatura f LEFT JOIN f.cliente c "
        + "WHERE p.createdAt >= :inicio AND p.createdAt < :fim ORDER BY p.createdAt DESC, p.id DESC")
    List<PagamentoRecebidoDTO> listarPagamentosEntre(@Param("inicio") LocalDateTime inicio, @Param("fim") LocalDateTime fim);
}
