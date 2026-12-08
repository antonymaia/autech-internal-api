package br.autech.springrestapi.service;

import br.autech.springrestapi.dtos.CobrancaLoteDTO;
import br.autech.springrestapi.model.Cliente;
import br.autech.springrestapi.model.Fatura;
import br.autech.springrestapi.model.enums.EstadoFatura;
import br.autech.springrestapi.model.enums.OrigemPagamento;
import br.autech.springrestapi.repository.FaturaRepository;
import br.autech.springrestapi.service.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class WhatsAppService {
   private final FaturaRepository faturaRepository;

   private static final Logger LOG_COBRANCA = LoggerFactory.getLogger("cobranca-whatsapp");

   private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");
   private static final DateTimeFormatter FORMATTER_DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
   /**
    * Timeouts menores que o do nginx (60s): sem eles uma Evolution API lenta segura a requisicao ate o
    * gateway responder 504 sem cabecalho CORS, e o painel ve erro de CORS em vez de "Mensagem nao enviada".
    */
   private static final RestTemplate restTemplate = criarRestTemplate();

   private static RestTemplate criarRestTemplate() {
      SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
      factory.setConnectTimeout(10_000);
      factory.setReadTimeout(30_000);
      return new RestTemplate(factory);
   }
   private static final ZoneId BRASIL = ZoneId.of("America/Sao_Paulo");
   /** Estados que o envio manual (e a cobranca em lote) considera pendentes. */
   private static final List<Integer> ESTADOS_COBRANCA_MANUAL =
      List.of(EstadoFatura.FECHADA.getCod(), EstadoFatura.VENCIDA.getCod(), EstadoFatura.ABERTA.getCod());

   /** Cobranca em lote: fatura vencendo amanha, vencendo hoje ou ja vencida. */
   public enum TipoCobrancaLote { AMANHA, HOJE, VENCIDA }

   /** Provedor do envio: "evolution" (Evolution API, Node) ou "evolution-go" (Evolution GO). */
   @Value("${whatsapp.provedor:evolution}")
   private String provedor;
   @Value("${whatsapp.evolution.base-url:}")
   private String baseUrl;
   @Value("${whatsapp.evolution.instance.name:}")
   private String instance;
   @Value("${whatsapp.evolution.api-key:}")
   private String apiKey;
   @Value("${whatsapp.evolution-go.base-url:}")
   private String goBaseUrl;
   /** Na Evolution GO o envio e autenticado pelo token da instancia, nao pela chave global. */
   @Value("${whatsapp.evolution-go.instance-token:}")
   private String goInstanceToken;
   @Value("${portal.url:https://pagar.autech.net.br}")
   private String portalUrl;
   @Value("${whatsapp.aviso-pagamento.telefones:}")
   private String telefonesAvisoPagamento;

   public enum AvisoFatura {
      FECHAMENTO("fechamento"),
      VESPERA("1 dia antes"),
      DIA_VENCIMENTO("dia do vencimento"),
      ATRASO("fatura vencida");

      private final String contexto;

      AvisoFatura(String contexto) {
         this.contexto = contexto;
      }
   }

   public void enviarMensagemTeste(String telefone) {
      if (!isConfigurado()) {
         log.warn("WhatsApp Evolution API não configurada. Mensagem de teste não enviada.");
         return;
      }
      String telefoneFormatado = normalizarTelefone(telefone);
      if (telefoneFormatado == null) {
         log.warn("Telefone inválido para teste: '{}'", telefone);
         return;
      }
      LocalDate vencimento = LocalDate.now(BRASIL).plusDays(1);
      String mensagem = montarMensagem(AvisoFatura.VESPERA, "", "00000000000",
         vencimento.format(FORMATTER), formatarValor(new BigDecimal("135.99")));
      enviar(telefoneFormatado, mensagem, log);
   }

   /**
    * Envia o aviso da fatura para o WhatsApp do cliente. Falhas e dados faltando
    * vao para o log de cobranca. Retorna true se a mensagem foi aceita pela API.
    */
   public boolean enviarAvisoFatura(Fatura fatura, AvisoFatura aviso) {
      String contexto = aviso.contexto;
      if (fatura == null || fatura.getCliente() == null
         || fatura.getValor() == null || fatura.getDataVencimento() == null) {
         LOG_COBRANCA.warn("[{}] Dados invalidos para envio (fatura, cliente, valor ou vencimento nulos). Fatura: {}",
            contexto, fatura != null ? fatura.getId() : null);
         return false;
      }

      Cliente cliente = fatura.getCliente();
      String nomeLog = nomeClienteParaLog(cliente);
      String vencimento = fatura.getDataVencimento().format(FORMATTER);
      String valor = formatarValor(fatura.getValor());

      if (!isConfigurado()) {
         LOG_COBRANCA.warn("[{}] WhatsApp Evolution API nao configurada. Fatura {} do cliente {} ({}) nao notificada. Vencimento: {}, Valor: {}",
            contexto, fatura.getId(), cliente.getCnpjCpf(), nomeLog, vencimento, valor);
         return false;
      }

      String telefone = cliente.getTelefone();
      if (telefone == null || telefone.isBlank()) {
         LOG_COBRANCA.warn("[{}] Cliente {} ({}) sem telefone cadastrado. Fatura {}, Vencimento: {}, Valor: {}",
            contexto, cliente.getCnpjCpf(), nomeLog, fatura.getId(), vencimento, valor);
         return false;
      }

      String telefoneFormatado = normalizarTelefone(telefone);
      if (telefoneFormatado == null) {
         LOG_COBRANCA.warn("[{}] Telefone invalido para cliente {} ({}): '{}'. Fatura {}, Vencimento: {}, Valor: {}",
            contexto, cliente.getCnpjCpf(), nomeLog, telefone, fatura.getId(), vencimento, valor);
         return false;
      }

      String mensagem = montarMensagem(aviso, resolverNomeCliente(cliente), cliente.getCnpjCpf(), vencimento, valor);

      try {
         ResponseEntity<String> response = doSend(telefoneFormatado, mensagem);
         log.info("WhatsApp [{}] enviado para {} ({}) tel {} - fatura {} - status {}",
            contexto, cliente.getCnpjCpf(), nomeLog, telefoneFormatado,
            fatura.getId(), response.getStatusCode());
         return true;
      } catch (Exception e) {
         LOG_COBRANCA.error("[{}] Falha ao enviar WhatsApp. Cliente: {} ({}), Telefone: {}, Fatura: {}, Vencimento: {}, Valor: {}, Erro: {}",
            contexto, cliente.getCnpjCpf(), nomeLog, telefoneFormatado,
            fatura.getId(), vencimento, valor, e.getMessage());
         return false;
      }
   }

   /**
    * Envio manual: cobra a fatura pendente (aberta, fechada ou vencida) mais antiga do cliente.
    */
   public void enviarMensagemCobranca(String cnpjCpf) {
      Fatura fatura = faturaCobradaNoEnvioManual(cnpjCpf)
         .orElseThrow(() -> new BadRequestException("Mensagem não enviada, cliente não possui fatura pendente"));
      LocalDate hoje = LocalDate.now(BRASIL);
      AvisoFatura aviso;
      if (fatura.getDataVencimento().isBefore(hoje)) aviso = AvisoFatura.ATRASO;
      else if (fatura.getDataVencimento().isEqual(hoje)) aviso = AvisoFatura.DIA_VENCIMENTO;
      else if (fatura.getDataVencimento().isEqual(hoje.plusDays(1))) aviso = AvisoFatura.VESPERA;
      else aviso = AvisoFatura.FECHAMENTO;

      if (!enviarAvisoFatura(fatura, aviso)) {
         throw new BadRequestException("Mensagem não enviada, verifique os dados do cliente");
      }
   }

   /** A fatura que o envio manual cobra: a pendente mais antiga do cliente. */
   private Optional<Fatura> faturaCobradaNoEnvioManual(String cnpjCpf) {
      return faturaRepository.findAllByCliente_CnpjCpfAndEstadoInOrderByDataVencimento(cnpjCpf, ESTADOS_COBRANCA_MANUAL)
         .stream().findFirst();
   }

   /**
    * Clientes para a cobranca em lote. Entra quem esta ativo e tem como fatura pendente mais antiga (a que o envio
    * manual cobra) uma que vence amanha, hoje ou que ja venceu, conforme o tipo: assim cada um recebe a mensagem
    * certa. Quem tem fatura na data mas uma anterior em aberto, ou nao tem telefone valido, volta separado.
    */
   @Transactional(readOnly = true)
   public CobrancaLoteDTO listarCobrancaLote(TipoCobrancaLote tipo) {
      LocalDate hoje = LocalDate.now(BRASIL);
      LocalDate alvo = tipo == TipoCobrancaLote.AMANHA ? hoje.plusDays(1) : hoje;

      List<Fatura> candidatas = tipo == TipoCobrancaLote.VENCIDA
         ? faturaRepository.findAllByDataVencimentoLessThanEqualAndEstadoIn(hoje.minusDays(1), ESTADOS_COBRANCA_MANUAL)
         : faturaRepository.findAllByDataVencimentoAndEstadoIn(alvo, ESTADOS_COBRANCA_MANUAL);

      Map<String, Cliente> clientes = new LinkedHashMap<>();
      for (Fatura fatura : candidatas) {
         Cliente cliente = fatura.getCliente();
         if (cliente != null && "S".equalsIgnoreCase(cliente.getAtivo())) clientes.putIfAbsent(cliente.getCnpjCpf(), cliente);
      }

      CobrancaLoteDTO resposta = new CobrancaLoteDTO(alvo);
      for (Cliente cliente : clientes.values()) {
         Optional<Fatura> cobrada = faturaCobradaNoEnvioManual(cliente.getCnpjCpf());
         if (cobrada.isEmpty() || cobrada.get().getDataVencimento() == null) continue;
         Fatura fatura = cobrada.get();
         String nome = nomeParaLista(cliente);

         boolean naData = tipo == TipoCobrancaLote.VENCIDA
            ? fatura.getDataVencimento().isBefore(hoje)
            : fatura.getDataVencimento().isEqual(alvo);
         if (!naData) {
            resposta.getComFaturaAnterior().add(new CobrancaLoteDTO.ClienteForaDaCobranca(cliente.getCnpjCpf(), nome,
               "Fatura de " + fatura.getDataVencimento().format(FORMATTER) + " em aberto"));
            continue;
         }

         if (normalizarTelefone(cliente.getTelefone()) == null) {
            String motivo = cliente.getTelefone() == null || cliente.getTelefone().isBlank()
               ? "Sem telefone no cadastro"
               : "Telefone inválido: " + cliente.getTelefone();
            resposta.getSemTelefone().add(new CobrancaLoteDTO.ClienteForaDaCobranca(cliente.getCnpjCpf(), nome, motivo));
            continue;
         }

         resposta.getClientes().add(new CobrancaLoteDTO.Cliente(cliente.getCnpjCpf(), nome, cliente.getTelefone(),
            fatura.getId(), fatura.getDataVencimento(), fatura.getValor(),
            Math.max(0, ChronoUnit.DAYS.between(fatura.getDataVencimento(), hoje))));
      }

      Comparator<String> porNome = Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER);
      resposta.getClientes().sort(Comparator.comparing(CobrancaLoteDTO.Cliente::getNome, porNome));
      resposta.getComFaturaAnterior().sort(Comparator.comparing(CobrancaLoteDTO.ClienteForaDaCobranca::getNome, porNome));
      resposta.getSemTelefone().sort(Comparator.comparing(CobrancaLoteDTO.ClienteForaDaCobranca::getNome, porNome));
      return resposta;
   }

   private String nomeParaLista(Cliente cliente) {
      if (cliente.getNome() != null && !cliente.getNome().isBlank()) return cliente.getNome();
      if (cliente.getRazaoSocialNome() != null && !cliente.getRazaoSocialNome().isBlank()) return cliente.getRazaoSocialNome();
      return cliente.getCnpjCpf();
   }

   /**
    * Avisa a AUTECH e o cliente que uma fatura foi paga (PIX do Mercado Pago ou baixa manual).
    * Roda depois do commit e em outra thread: uma falha aqui vai para o log de cobranca e nao
    * afeta a baixa da fatura.
    */
   @Async
   @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
   public void enviarAvisoPagamento(PagamentoConfirmadoEvent evento) {
      String valor = formatarValor(evento.getValor());

      if (!isConfigurado()) {
         LOG_COBRANCA.warn("[pagamento confirmado] WhatsApp Evolution API nao configurada. Fatura {} do cliente {} paga, Valor: {}",
            evento.getFaturaId(), evento.getCnpjCpf(), valor);
         return;
      }

      String contextoInterno = "aviso interno de pagamento";
      if (telefonesAvisoPagamento.isBlank()) {
         LOG_COBRANCA.warn("[{}] Nenhum numero configurado. Fatura {} do cliente {} paga, Valor: {}",
            contextoInterno, evento.getFaturaId(), evento.getCnpjCpf(), valor);
      } else {
         String mensagem = montarMensagemPagamento(evento, valor);
         for (String telefone : telefonesAvisoPagamento.split(",")) {
            enviarMensagemPagamento(contextoInterno, telefone, mensagem, evento, valor);
         }
      }

      enviarMensagemPagamento("confirmacao de pagamento ao cliente", evento.getTelefoneCliente(),
         montarMensagemConfirmacaoCliente(evento, valor), evento, valor);
   }

   /** Cada destino e tentado por conta propria: uma falha nao impede o envio aos demais. */
   private void enviarMensagemPagamento(String contexto, String telefone, String mensagem,
                                        PagamentoConfirmadoEvent evento, String valor) {
      String telefoneFormatado = normalizarTelefone(telefone);
      if (telefoneFormatado == null) {
         LOG_COBRANCA.warn("[{}] Telefone ausente ou invalido: '{}'. Fatura {} do cliente {} paga, Valor: {}",
            contexto, telefone, evento.getFaturaId(), evento.getCnpjCpf(), valor);
         return;
      }

      try {
         ResponseEntity<String> response = doSend(telefoneFormatado, mensagem);
         log.info("WhatsApp [{}] enviado para {} - fatura {} - status {}",
            contexto, telefoneFormatado, evento.getFaturaId(), response.getStatusCode());
      } catch (Exception e) {
         LOG_COBRANCA.error("[{}] Falha ao enviar WhatsApp. Telefone: {}, Fatura: {}, Cliente: {}, Valor: {}, Erro: {}",
            contexto, telefoneFormatado, evento.getFaturaId(), evento.getCnpjCpf(), valor, e.getMessage());
      }
   }

   private String montarMensagemConfirmacaoCliente(PagamentoConfirmadoEvent evento, String valor) {
      String nome = evento.getNomeResponsavel();
      if (nome == null || nome.isBlank()) nome = evento.getNomeCliente();
      String saudacao = nome == null || nome.isBlank() ? "Olá! 👋" : "Olá, " + nome + "! 👋";

      String bloqueio = evento.isClienteBloqueado()
         ? "⚠️ Seu sistema continua bloqueado porque ainda há outra fatura em atraso. "
            + "Ele será desbloqueado automaticamente após o pagamento."
         : "Caso seu sistema esteja bloqueado, ele será desbloqueado automaticamente.";

      return saudacao + "\n\n"
         + "✅ Recebemos o pagamento da sua fatura *AUTECH*.\n\n"
         + "💰 Valor: *" + valor + "*\n\n"
         + bloqueio + "\n\n"
         + "Obrigado! Dúvidas? Entre em contato conosco. 😊";
   }

   private String montarMensagemPagamento(PagamentoConfirmadoEvent evento, String valor) {
      String nome = evento.getNomeCliente() != null ? evento.getNomeCliente() : "sem nome";
      String responsavel = evento.getNomeResponsavel() == null || evento.getNomeResponsavel().isBlank()
         ? "não informado"
         : evento.getNomeResponsavel();
      boolean manual = evento.getOrigem() == OrigemPagamento.MANUAL;
      String origem = manual ? "Baixa manual" : "Mercado Pago";
      // A baixa manual e sempre do PIX recebido na conta do Bradesco.
      String forma = manual ? "PIX BRADESCO" : evento.getFormaPagamento();
      return "✅ *Pagamento Recebido*\n\n"
         + "🏦 Origem: *" + origem + "*\n"
         + "💳 Forma: *" + forma + "*\n"
         + "🙋 Responsável: *" + responsavel + "*\n"
         + "👤 Cliente: *" + nome + "*\n"
         + "🪪 CPF/CNPJ: " + evento.getCnpjCpf() + "\n"
         + "🧾 Fatura: *" + evento.getFaturaId() + "*\n"
         + "💰 Valor: *" + valor + "*\n"
         + "🕒 Pago em: " + evento.getDataPagamento().format(FORMATTER_DATA_HORA);
   }

   private String montarMensagem(AvisoFatura aviso, String nome, String cnpjCpf, String vencimento, String valor) {
      String abertura;
      String fechamento = "Evite a interrupção do serviço realizando o pagamento em dia.\n\n";
      switch (aviso) {
         case FECHAMENTO:
            abertura = "Sua fatura *AUTECH* foi fechada e já está disponível para pagamento.";
            break;
         case VESPERA:
            abertura = "Passando para lembrar que sua fatura *AUTECH* vence *amanhã*.";
            break;
         case DIA_VENCIMENTO:
            abertura = "Passando para lembrar que sua fatura *AUTECH* vence *hoje*.";
            break;
         default:
            abertura = "Identificamos que sua fatura *AUTECH* ainda está *em aberto*.";
            fechamento = "";
      }

      return "Olá, " + nome + "! 👋\n\n"
         + abertura + "\n\n"
         + "📅 Vencimento: *" + vencimento + "*\n"
         + "💰 Valor: *" + valor + "*\n\n"
         + "👉 *Toque no link para ver sua fatura e gerar o PIX:*\n"
         + portalUrl + "/login#" + cnpjCpf + "\n\n"
         + "⚠️ Pague somente pelo código PIX gerado no portal.\n\n"
         + fechamento
         + "Dúvidas? Entre em contato conosco. 😊";
   }

   private String formatarValor(BigDecimal valor) {
      return "R$ " + valor.setScale(2, RoundingMode.HALF_UP).toPlainString().replace(".", ",");
   }

   private void enviar(String telefone, String mensagem, Logger errorLogger) {
      try {
         ResponseEntity<String> response = doSend(telefone, mensagem);
         log.info("WhatsApp enviado para {} - status {}", telefone, response.getStatusCode());
      } catch (Exception e) {
         errorLogger.error("Erro ao enviar WhatsApp para {}: {}", telefone, e.getMessage());
         throw new BadRequestException("Mensagem não enviada!");
      }
   }

   /** As duas APIs recebem o mesmo corpo ({number, text}); mudam a URL e a chave do cabecalho apikey. */
   private ResponseEntity<String> doSend(String telefone, String mensagem) {
      String url;
      HttpHeaders headers = new HttpHeaders();
      headers.setContentType(MediaType.APPLICATION_JSON);
      if (usaEvolutionGo()) {
         url = semBarraNoFim(goBaseUrl) + "/send/text";
         headers.set("apikey", goInstanceToken);
      } else {
         url = semBarraNoFim(baseUrl) + "/message/sendText/" + instance;
         headers.set("apikey", apiKey);
      }

      Map<String, Object> payload = new LinkedHashMap<>();
      payload.put("number", telefone);
      payload.put("text", mensagem);

      return restTemplate.postForEntity(url, new HttpEntity<>(payload, headers), String.class);
   }

   private boolean usaEvolutionGo() {
      return "evolution-go".equalsIgnoreCase(provedor == null ? "" : provedor.trim());
   }

   private static String semBarraNoFim(String url) {
      return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
   }

   private boolean isConfigurado() {
      if (usaEvolutionGo()) {
         return preenchido(goBaseUrl) && preenchido(goInstanceToken);
      }
      return preenchido(baseUrl) && preenchido(instance) && preenchido(apiKey);
   }

   private static boolean preenchido(String valor) {
      return valor != null && !valor.isBlank();
   }

   private String normalizarTelefone(String telefone) {
      if (telefone == null || telefone.isBlank()) return null;

      String d = telefone.replaceAll("\\D", "");
      if (d.length() < 8) return null;

      // Já completo: 55 + DDD + 9 + 8 dígitos = 13
      if (d.length() == 13 && d.startsWith("55")) return d;

      // Tem código do país 55 mas formato irregular: remove e reprocessa
      if (d.startsWith("55") && d.length() > 11) d = d.substring(2);

      // DDD 81 + 9 + 8 dígitos = 11 (sem código do país)
      if (d.length() == 11 && d.startsWith("81")) return "55" + d;

      // DDD 81 + 8 dígitos = 10 (formato antigo sem o dígito 9)
      if (d.length() == 10 && d.startsWith("81")) return "5581" + "9" + d.substring(2);

      // 9 + 8 dígitos = 9 (sem DDD, com dígito 9)
      if (d.length() == 9 && d.startsWith("9")) return "5581" + d;

      // 8 dígitos: formato antigo sem DDD e sem o dígito 9
      if (d.length() == 8) return "5581" + "9" + d;

      // Fallback: pega os últimos 8 dígitos e monta o número completo
      return "5581" + "9" + d.substring(d.length() - 8);
   }

   private String resolverNomeCliente(Cliente cliente) {
      String nomeResp = cliente.getNomeResponsavel();
      if (nomeResp != null && !nomeResp.isBlank()) return nomeResp;
      return cliente.getNome() != null ? cliente.getNome() : "";
   }

   private String nomeClienteParaLog(Cliente cliente) {
      String nomeResp = cliente.getNomeResponsavel();
      if (nomeResp != null && !nomeResp.isBlank()) return nomeResp;
      return cliente.getNome() != null ? cliente.getNome() : "sem nome";
   }
}
