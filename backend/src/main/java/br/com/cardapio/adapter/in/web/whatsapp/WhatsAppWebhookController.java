package br.com.cardapio.adapter.in.web.whatsapp;

import br.com.cardapio.application.port.in.whatsapp.InboundWhatsAppMessage;
import br.com.cardapio.application.port.in.whatsapp.ReceiveWhatsAppUseCase;
import io.swagger.v3.oas.annotations.Hidden;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;

/**
 * O aviso do WhatsApp (webhook da Cloud API da Meta, ADR 0016, seção 11). Não tem login: quem chama é
 * a Meta. Vale só com a assinatura dela (X-Hub-Signature-256: o HMAC-SHA256 do corpo com o segredo do
 * app), conferida antes de ler qualquer coisa; sem o segredo configurado, recusa tudo. Fora da
 * documentação da API (não é para o front).
 *
 * <ul>
 *   <li>GET: a Meta confere o endereço uma vez, com o token de verificação que cadastramos lá;</li>
 *   <li>POST "messages": um cliente escreveu ao número do restaurante;</li>
 *   <li>POST "smb_message_echoes": a equipe respondeu pelo app WhatsApp Business (a coexistência).</li>
 * </ul>
 *
 * <p>Os status de entrega e o resto são ignorados. Sempre 200 depois da assinatura certa, para a Meta
 * não repetir o aviso. Nada da mensagem vai para o log (telefone e texto são dados pessoais).
 */
@RestController
@Hidden
class WhatsAppWebhookController {

    static final String PATH = "/api/v1/webhooks/whatsapp";
    private static final Logger log = LoggerFactory.getLogger(WhatsAppWebhookController.class);

    private final ReceiveWhatsAppUseCase receive;
    private final JsonMapper json;
    private final byte[] appSecret;
    private final byte[] verifyToken;

    WhatsAppWebhookController(ReceiveWhatsAppUseCase receive, JsonMapper json,
                              @Value("${app.whatsapp.app-secret:}") String appSecret,
                              @Value("${app.whatsapp.verify-token:}") String verifyToken) {
        this.receive = receive;
        this.json = json;
        this.appSecret = appSecret.getBytes(StandardCharsets.UTF_8);
        this.verifyToken = verifyToken.getBytes(StandardCharsets.UTF_8);
    }

    @GetMapping(value = PATH, produces = MediaType.TEXT_PLAIN_VALUE)
    ResponseEntity<String> verify(@RequestParam(name = "hub.mode", defaultValue = "") String mode,
                                  @RequestParam(name = "hub.verify_token", defaultValue = "") String token,
                                  @RequestParam(name = "hub.challenge", defaultValue = "") String challenge) {
        if (verifyToken.length == 0 || !"subscribe".equals(mode)
                || !MessageDigest.isEqual(verifyToken, token.getBytes(StandardCharsets.UTF_8))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(challenge);
    }

    @PostMapping(PATH)
    ResponseEntity<Void> receive(@RequestHeader(name = "X-Hub-Signature-256", defaultValue = "") String signature,
                                 @RequestBody(required = false) byte[] body) {
        if (body == null || !signed(body, signature)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        JsonNode root;
        try {
            root = json.readTree(body);
        } catch (JacksonException e) {
            return ResponseEntity.ok().build();
        }
        for (JsonNode entry : root.path("entry")) {
            for (JsonNode change : entry.path("changes")) {
                JsonNode value = change.path("value");
                String phoneNumberId = value.path("metadata").path("phone_number_id").asString(null);
                switch (change.path("field").asString("")) {
                    case "messages" -> messages(phoneNumberId, value);
                    case "smb_message_echoes" -> echoes(phoneNumberId, value);
                    default -> {
                        // Status de entrega, mudanças da conta e o resto: nada a fazer.
                    }
                }
            }
        }
        return ResponseEntity.ok().build();
    }

    private void messages(String phoneNumberId, JsonNode value) {
        for (JsonNode message : value.path("messages")) {
            String from = message.path("from").asString(null);
            String name = null;
            for (JsonNode contact : value.path("contacts")) {
                if (contact.path("wa_id").asString("").equals(from)) {
                    name = contact.path("profile").path("name").asString(null);
                }
            }
            String text = "text".equals(message.path("type").asString("")) ? message.path("text").path("body")
                    .asString(null) : null;
            try {
                receive.received(new InboundWhatsAppMessage(phoneNumberId, from, name, text,
                        timestamp(message)));
            } catch (RuntimeException e) {
                // Uma mensagem com problema não derruba as outras do mesmo aviso (nem faz a Meta repetir).
                log.warn("Falha ao tratar uma mensagem do WhatsApp: {}", e.getClass().getSimpleName());
            }
        }
    }

    private void echoes(String phoneNumberId, JsonNode value) {
        for (JsonNode echo : value.path("message_echoes")) {
            try {
                receive.staffReplied(phoneNumberId, echo.path("to").asString(null), timestamp(echo));
            } catch (RuntimeException e) {
                log.warn("Falha ao tratar uma resposta da equipe no WhatsApp: {}", e.getClass().getSimpleName());
            }
        }
    }

    private static Instant timestamp(JsonNode message) {
        long seconds = message.path("timestamp").asLong(0);
        return seconds > 0 ? Instant.ofEpochSecond(seconds) : null;
    }

    /** A assinatura da Meta confere, em tempo constante. Sem o segredo configurado, nada confere. */
    private boolean signed(byte[] body, String signature) {
        if (appSecret.length == 0 || !signature.startsWith("sha256=")) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(appSecret, "HmacSHA256"));
            byte[] expected = HexFormat.of().formatHex(mac.doFinal(body)).getBytes(StandardCharsets.US_ASCII);
            return MessageDigest.isEqual(expected,
                    signature.substring("sha256=".length()).toLowerCase().getBytes(StandardCharsets.US_ASCII));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 indisponível", e);
        }
    }
}
