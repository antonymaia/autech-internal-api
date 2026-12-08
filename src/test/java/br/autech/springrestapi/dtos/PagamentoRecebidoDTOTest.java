package br.autech.springrestapi.dtos;

import br.autech.springrestapi.model.Pagamento;
import br.autech.springrestapi.model.PagamentoDinheiro;
import br.autech.springrestapi.model.PagamentoPix;
import br.autech.springrestapi.model.enums.OrigemPagamento;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PagamentoRecebidoDTOTest {

    private static String forma(Pagamento pagamento) {
        return new PagamentoRecebidoDTO(pagamento, 1L, null, null, null).getForma();
    }

    private static PagamentoPix pix(OrigemPagamento origem) {
        PagamentoPix pix = new PagamentoPix();
        pix.setOrigem(origem);
        return pix;
    }

    @Test
    void pixDaBaixaManualEhDoBradesco() {
        assertEquals("Pix - Bradesco", forma(pix(OrigemPagamento.MANUAL)));
    }

    @Test
    void pixDoWebhookEhDoMercadoLivre() {
        assertEquals("Pix - Mercado Livre", forma(pix(OrigemPagamento.MERCADO_PAGO)));
    }

    @Test
    void pixSemOrigemMostraSoPix() {
        assertEquals("PIX", forma(pix(null)));
    }

    @Test
    void outrasFormasNaoMostramAConta() {
        PagamentoDinheiro dinheiro = new PagamentoDinheiro();
        dinheiro.setOrigem(OrigemPagamento.MANUAL);
        assertEquals("Dinheiro", forma(dinheiro));
    }

    @Test
    void origemQueVemNoJsonEhIgnorada() throws Exception {
        Pagamento lido = new ObjectMapper().readValue(
                "{\"tipo\":\"pix\",\"valorPagamento\":10,\"origem\":\"MERCADO_PAGO\"}", Pagamento.class);
        assertNull(lido.getOrigem());
    }
}
