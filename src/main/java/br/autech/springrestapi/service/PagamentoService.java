package br.autech.springrestapi.service;

import br.autech.springrestapi.dtos.PagamentoRecebidoDTO;
import br.autech.springrestapi.dtos.PagamentosRecebidosDTO;
import br.autech.springrestapi.dtos.TipoPagamentoDTO;
import br.autech.springrestapi.model.enums.TipoPagamento;
import br.autech.springrestapi.repository.PagamentoFaturaRepository;
import br.autech.springrestapi.service.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PagamentoService {

    /** A consulta não é paginada: o limite segura o tamanho da resposta. */
    private static final long MAXIMO_DIAS_CONSULTA = 366;

    private final PagamentoFaturaRepository pagamentoFaturaRepository;

    public List<TipoPagamentoDTO> listarTipos() {
        return Arrays.stream(TipoPagamento.values())
                .map(t -> new TipoPagamentoDTO(t.getCodigo(), t.getDescricao()))
                .collect(Collectors.toList());
    }

    /** Pagamentos registrados de "de" até "ate", ambos inclusive, pela data do registro (como a arrecadação da home). */
    @Transactional(readOnly = true)
    public PagamentosRecebidosDTO listarRecebidos(LocalDate de, LocalDate ate) {
        if (de.isAfter(ate)) {
            throw new BadRequestException("A data inicial está depois da data final.");
        }
        if (ChronoUnit.DAYS.between(de, ate) >= MAXIMO_DIAS_CONSULTA) {
            throw new BadRequestException("O período pode ter no máximo " + MAXIMO_DIAS_CONSULTA + " dias.");
        }
        List<PagamentoRecebidoDTO> pagamentos =
                pagamentoFaturaRepository.listarPagamentosEntre(de.atStartOfDay(), ate.plusDays(1).atStartOfDay());
        BigDecimal total = pagamentos.stream()
                .map(PagamentoRecebidoDTO::getValor)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new PagamentosRecebidosDTO(total, pagamentos);
    }
}
