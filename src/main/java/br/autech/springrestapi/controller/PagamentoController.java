package br.autech.springrestapi.controller;

import br.autech.springrestapi.dtos.PagamentosRecebidosDTO;
import br.autech.springrestapi.dtos.TipoPagamentoDTO;
import br.autech.springrestapi.service.PagamentoService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/pagamento")
@RequiredArgsConstructor
public class PagamentoController {

    private final PagamentoService pagamentoService;

    @GetMapping("/tipos")
    public ResponseEntity<List<TipoPagamentoDTO>> listarTipos() {
        return ResponseEntity.ok(pagamentoService.listarTipos());
    }

    /** "de" e "ate" (yyyy-MM-dd), ambos inclusive. Exige o token de um colaborador (SecurityConfig). */
    @GetMapping("/recebidos")
    public ResponseEntity<PagamentosRecebidosDTO> listarRecebidos(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        return ResponseEntity.ok(pagamentoService.listarRecebidos(de, ate));
    }
}
