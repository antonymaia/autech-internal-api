package br.autech.springrestapi.service;

import br.autech.springrestapi.repository.FaturaRepository;
import br.autech.springrestapi.service.exception.BadRequestException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WhatsAppServiceEvolutionGoTest {

    private final List<MockClientHttpRequest> enviados = new ArrayList<>();
    private RestTemplate restTemplate;
    private ClientHttpRequestFactory factoryOriginal;
    private WhatsAppService service;

    @BeforeEach
    void setUp() {
        restTemplate = (RestTemplate) ReflectionTestUtils.getField(WhatsAppService.class, "restTemplate");
        factoryOriginal = restTemplate.getRequestFactory();
        restTemplate.setRequestFactory((uri, method) -> {
            MockClientHttpRequest request = new MockClientHttpRequest(method, uri);
            request.setResponse(new MockClientHttpResponse("{\"message\":\"success\"}".getBytes(), HttpStatus.OK));
            enviados.add(request);
            return request;
        });

        service = new WhatsAppService(Mockito.mock(FaturaRepository.class));
        ReflectionTestUtils.setField(service, "provedor", "evolution-go");
        ReflectionTestUtils.setField(service, "goBaseUrl", "http://go.test/");
        ReflectionTestUtils.setField(service, "goInstanceToken", "token-instancia");
        ReflectionTestUtils.setField(service, "baseUrl", "http://evolution.test");
        ReflectionTestUtils.setField(service, "instance", "instancia");
        ReflectionTestUtils.setField(service, "apiKey", "chave-global");
        ReflectionTestUtils.setField(service, "portalUrl", "https://pagar.autech.net.br");
    }

    @AfterEach
    void tearDown() {
        restTemplate.setRequestFactory(factoryOriginal);
    }

    @Test
    void enviaPelaRotaDaEvolutionGoComOTokenDaInstancia() {
        service.enviarMensagemTeste("81971122029");

        assertEquals(1, enviados.size());
        MockClientHttpRequest request = enviados.get(0);
        assertEquals("http://go.test/send/text", request.getURI().toString());
        assertEquals("token-instancia", request.getHeaders().getFirst("apikey"));
        String corpo = request.getBodyAsString();
        assertTrue(corpo.contains("\"number\":\"5581971122029\""), corpo);
        assertTrue(corpo.contains("\"text\":"), corpo);
    }

    @Test
    void semTokenDaInstanciaNaoEnvia() {
        ReflectionTestUtils.setField(service, "goInstanceToken", " ");

        service.enviarMensagemTeste("81971122029");

        assertTrue(enviados.isEmpty());
    }

    @Test
    void provedorPadraoContinuaNaEvolutionAntiga() {
        ReflectionTestUtils.setField(service, "provedor", "evolution");

        service.enviarMensagemTeste("81971122029");

        assertEquals(1, enviados.size());
        assertEquals("http://evolution.test/message/sendText/instancia", enviados.get(0).getURI().toString());
        assertEquals("chave-global", enviados.get(0).getHeaders().getFirst("apikey"));
    }

    @Test
    void erroDaEvolutionGoViraMensagemNaoEnviada() {
        restTemplate.setRequestFactory((uri, method) -> {
            MockClientHttpRequest request = new MockClientHttpRequest(method, uri);
            request.setResponse(new MockClientHttpResponse("{\"error\":\"not connected\"}".getBytes(), HttpStatus.INTERNAL_SERVER_ERROR));
            return request;
        });

        assertThrows(BadRequestException.class, () -> service.enviarMensagemTeste("81971122029"));
    }
}
