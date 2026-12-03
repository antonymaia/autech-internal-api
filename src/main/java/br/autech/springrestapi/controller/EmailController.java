package br.autech.springrestapi.controller;

import br.autech.springrestapi.service.EmailArquivoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Envio de e-mail para outras APIs da Autech; exige a chave X-API-Key (ver SecurityConfig). */
@RestController
@RequestMapping("/email")
@RequiredArgsConstructor
public class EmailController {

   private final EmailArquivoService emailArquivoService;

   @PostMapping(value = "/arquivo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
   public ResponseEntity<Void> enviarArquivo(
      @RequestParam("destinatario") String destinatario,
      @RequestParam("assunto") String assunto,
      @RequestParam(value = "mensagem", required = false) String mensagem,
      @RequestPart("arquivo") MultipartFile arquivo
   ) {
      emailArquivoService.enviar(destinatario, assunto, mensagem, arquivo);
      return ResponseEntity.noContent().build();
   }
}
