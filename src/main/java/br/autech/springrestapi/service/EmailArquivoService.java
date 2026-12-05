package br.autech.springrestapi.service;

import br.autech.springrestapi.service.exception.BadRequestException;
import br.autech.springrestapi.service.exception.InternalServerError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.mail.MessagingException;
import javax.mail.internet.MimeMessage;
import java.io.IOException;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Envia um arquivo anexo por e-mail a pedido de outra API da Autech (ex.: o SPED gerado pela API do tenant,
 * mandado ao contador do cliente). O remetente é a conta configurada em spring.mail.username.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailArquivoService {

   private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
   /** Limite do anexo: um SPED mensal de loja fica bem abaixo disso; acima, o SMTP do Gmail recusa. */
   private static final long TAMANHO_MAXIMO = 20L * 1024 * 1024;

   private final JavaMailSender mailSender;
   private final Environment environment;

   public void enviar(String destinatario, String assunto, String mensagem, MultipartFile arquivo) {
      if (destinatario == null || !EMAIL.matcher(destinatario.trim()).matches()) {
         throw new BadRequestException("Informe um e-mail de destino válido");
      }
      if (assunto == null || assunto.isBlank()) {
         throw new BadRequestException("Informe o assunto do e-mail");
      }
      if (arquivo == null || arquivo.isEmpty()) {
         throw new BadRequestException("Envie o arquivo a anexar");
      }
      if (arquivo.getSize() > TAMANHO_MAXIMO) {
         throw new BadRequestException("O arquivo passa de 20 MB e não pode ir por e-mail");
      }

      try {
         MimeMessage email = mailSender.createMimeMessage();
         MimeMessageHelper helper = new MimeMessageHelper(email, true, "UTF-8");
         helper.setFrom(Objects.requireNonNull(environment.getProperty("spring.mail.username")));
         helper.setTo(destinatario.trim());
         helper.setSubject(assunto.trim());
         helper.setText(mensagem == null ? "" : mensagem, false);
         String nome = arquivo.getOriginalFilename() == null || arquivo.getOriginalFilename().isBlank()
            ? "arquivo.txt" : arquivo.getOriginalFilename();
         helper.addAttachment(nome, new ByteArrayResource(arquivo.getBytes()));
         mailSender.send(email);
      } catch (MessagingException | IOException | MailException e) {
         log.error("Falha ao enviar o e-mail com anexo para {}: {}", destinatario, e.getMessage());
         throw new InternalServerError("Não foi possível enviar o e-mail agora. Tente de novo mais tarde");
      }
   }
}
