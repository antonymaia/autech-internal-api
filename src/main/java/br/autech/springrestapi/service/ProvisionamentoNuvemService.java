package br.autech.springrestapi.service;

import br.autech.springrestapi.repository.ClienteRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

@Slf4j
@Service
public class ProvisionamentoNuvemService {

    private static final String SITUACAO_CONCLUIDO = "CONCLUIDO";

    private final ClienteService clienteService;
    private final ClienteRepository clienteRepository;
    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate;
    private final String urlTenantApi;
    private final String chaveTenantApi;

    public ProvisionamentoNuvemService(ClienteService clienteService,
                                       ClienteRepository clienteRepository,
                                       ObjectMapper objectMapper,
                                       RestTemplateBuilder restTemplateBuilder,
                                       @Value("${tenant.api.url}") String urlTenantApi,
                                       @Value("${tenant.api.admin-key:}") String chaveTenantApi) {
        this.clienteService = clienteService;
        this.clienteRepository = clienteRepository;
        this.objectMapper = objectMapper;
        this.restTemplate = restTemplateBuilder
                .setConnectTimeout(Duration.ofSeconds(10))
                .setReadTimeout(Duration.ofSeconds(30))
                .build();
        this.urlTenantApi = urlTenantApi;
        this.chaveTenantApi = chaveTenantApi;
    }

    public ResponseEntity<JsonNode> provisionar(String cnpjCpf, ObjectNode empresa) {
        clienteService.findByCnpjCpf(cnpjCpf);
        ObjectNode corpo = objectMapper.createObjectNode();
        corpo.put("cnpjCpf", cnpjCpf);
        corpo.set("empresa", empresa);
        log.info("Provisionamento do banco nuvem solicitado para o cliente {}", cnpjCpf);
        return chamar(HttpMethod.POST, "/admin/tenant/provisionar", corpo);
    }

    public ResponseEntity<JsonNode> situacao(String cnpjCpf) {
        ResponseEntity<JsonNode> resposta = chamar(HttpMethod.GET, "/admin/tenant/" + cnpjCpf + "/provisionamento", null);
        JsonNode corpo = resposta.getBody();
        if (corpo != null && SITUACAO_CONCLUIDO.equals(corpo.path("situacao").asText())
                && clienteRepository.marcarClienteNuvem(cnpjCpf) > 0) {
            log.info("Cliente {} marcado como nuvem após o provisionamento", cnpjCpf);
        }
        return resposta;
    }

    private ResponseEntity<JsonNode> chamar(HttpMethod metodo, String caminho, JsonNode corpo) {
        if (chaveTenantApi.isBlank()) {
            return erro(HttpStatus.SERVICE_UNAVAILABLE, "TENANT_ADMIN_API_KEY não configurada na API administrativa");
        }
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.set("X-API-Key", chaveTenantApi);
        try {
            ResponseEntity<JsonNode> resposta = restTemplate.exchange(
                    urlTenantApi + caminho, metodo, new HttpEntity<>(corpo, cabecalhos), JsonNode.class);
            return ResponseEntity.status(resposta.getStatusCode()).body(resposta.getBody());
        } catch (HttpStatusCodeException e) {
            return ResponseEntity.status(e.getStatusCode()).body(corpoDoErro(e));
        } catch (ResourceAccessException e) {
            log.error("API do sistema nuvem fora do alcance em {}", urlTenantApi, e);
            return erro(HttpStatus.BAD_GATEWAY, "A API do sistema nuvem não respondeu. Tente de novo em instantes");
        }
    }

    private JsonNode corpoDoErro(HttpStatusCodeException e) {
        String texto = e.getResponseBodyAsString();
        try {
            JsonNode corpo = objectMapper.readTree(texto);
            if (corpo != null && corpo.isObject()) {
                return corpo;
            }
        } catch (Exception ignorada) {
            log.debug("Resposta de erro da API do sistema nuvem não é JSON: {}", texto);
        }
        return mensagem(texto.isBlank() ? e.getStatusText() : texto);
    }

    private ResponseEntity<JsonNode> erro(HttpStatus status, String mensagem) {
        return ResponseEntity.status(status).body(mensagem(mensagem));
    }

    private JsonNode mensagem(String texto) {
        return objectMapper.createObjectNode().put("message", texto);
    }
}
