package br.autech.springrestapi.controller;

import br.autech.springrestapi.dtos.ClienteDTO;
import br.autech.springrestapi.dtos.ClienteNovoDTO;
import br.autech.springrestapi.dtos.ClienteNuvemDTO;
import br.autech.springrestapi.model.Cliente;
import br.autech.springrestapi.dtos.ClienteDevedorDTO;
import br.autech.springrestapi.service.ClienteService;
import br.autech.springrestapi.service.FaturaService;
import br.autech.springrestapi.service.ProvisionamentoNuvemService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.BeanUtils;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import javax.validation.Valid;
import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/cliente")
public class ClienteController {

    private final ClienteService clienteService;

    private final FaturaService faturaService;

    private final ProvisionamentoNuvemService provisionamentoNuvemService;

    public ClienteController(ClienteService clienteService, FaturaService faturaService,
                             ProvisionamentoNuvemService provisionamentoNuvemService) {
        this.clienteService = clienteService;
        this.faturaService = faturaService;
        this.provisionamentoNuvemService = provisionamentoNuvemService;
    }

    @RequestMapping(method = RequestMethod.GET)
    public ResponseEntity<List<Cliente>> findAll(){
        List<Cliente> clienteList = clienteService.findAll();
        return ResponseEntity.ok().body(clienteList);
    }

    @RequestMapping(value = "/{cnpjCpf}", method = RequestMethod.GET)
    public ResponseEntity<Cliente> findByCnpjCpf(@PathVariable String cnpjCpf){
        return ResponseEntity.ok().body(clienteService.findByCnpjCpf(cnpjCpf));
    }

    /** Todos os clientes com fatura vencida e nao paga, ativos ou nao. */
    @GetMapping("/devedores")
    public ResponseEntity<List<ClienteDevedorDTO>> listarDevedores(){
        return ResponseEntity.ok().body(faturaService.listarClientesDevedores());
    }

    /** Clientes que usam o sistema nuvem (CLIENTE_NUVEM = 'S'), consumido pela API do sistema nuvem. */
    @GetMapping("/nuvem")
    public ResponseEntity<List<ClienteNuvemDTO>> listarClientesNuvem(){
        return ResponseEntity.ok().body(clienteService.listarClientesNuvem());
    }

    @PostMapping("/{cnpjCpf}/nuvem/provisionar")
    public ResponseEntity<JsonNode> provisionarNuvem(@PathVariable String cnpjCpf, @RequestBody ObjectNode empresa){
        return provisionamentoNuvemService.provisionar(cnpjCpf, empresa);
    }

    @GetMapping("/{cnpjCpf}/nuvem/provisionamento")
    public ResponseEntity<JsonNode> situacaoProvisionamentoNuvem(@PathVariable String cnpjCpf){
        return provisionamentoNuvemService.situacao(cnpjCpf);
    }

    @RequestMapping(value = "/search", method = RequestMethod.GET)
    public ResponseEntity<Page<ClienteDTO>> search(
            @RequestParam(value = "searchId", required = false, defaultValue = "1") int searchId,
            @RequestParam(value = "searchTerm", required = false, defaultValue = "")  String searchTerm,
            @RequestParam(value = "page", required = false, defaultValue = "0") int page,
            @RequestParam(value = "size", required = false, defaultValue = "20") int size
    ){
        return ResponseEntity.ok().body(clienteService.search(searchId, searchTerm, page, size));
    }

    @RequestMapping(method = RequestMethod.POST)
    public ResponseEntity<Void> insert(@Valid @RequestBody ClienteNovoDTO clienteNovoDTO){
        Cliente clienteEntity = new Cliente();
        BeanUtils.copyProperties(clienteNovoDTO, clienteEntity);
        clienteEntity = clienteService.insert(clienteEntity);

        URI uri = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(clienteEntity.getCnpjCpf()).toUri();
        return ResponseEntity.created(uri).build();
    }

    @RequestMapping(value = "/{cnpjCpf}", method = RequestMethod.DELETE)
    public ResponseEntity<Void> delete(@PathVariable String cnpjCpf){
        clienteService.delete(cnpjCpf);
        return ResponseEntity.ok().build();
    }

    @RequestMapping(method = RequestMethod.PUT)
    public ResponseEntity<Cliente> update(@RequestBody Cliente cliente){

        return ResponseEntity.ok().body(this.clienteService.update(cliente));
    }

    @RequestMapping(value = "/chave/{cnpjCpf}",method = RequestMethod.GET)
    public ResponseEntity<String> getChave(@PathVariable String cnpjCpf){
        return ResponseEntity.ok().body(clienteService.getChave(cnpjCpf).toString());
    }

    @RequestMapping(value = "/id/{id}", method = RequestMethod.GET)
    public ResponseEntity<Cliente> findById(@PathVariable String id){
        return ResponseEntity.ok().body(clienteService.findById(id));
    }

    @GetMapping(value = "/count/ativo/{ativo}")
    public ResponseEntity<Long> countClientesByAtivo(@PathVariable String ativo){
        return ResponseEntity.ok().body(clienteService.countClientesByAtivo(ativo));
    }

    @GetMapping(value = "/count/bloqueado/{bloqueado}")
    public ResponseEntity<Long> countClientesByBloqueado(@PathVariable String bloqueado){
        return ResponseEntity.ok().body(clienteService.countClientesByBloqueado(bloqueado));
    }

}
