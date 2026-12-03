package br.com.cardapio.adapter.out.messaging;

import br.com.cardapio.application.port.out.messaging.MessagingPort;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.customer.exception.MessagingUnavailableException;
import br.com.cardapio.domain.shared.model.PhoneNumber;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/**
 * Manda a mensagem pela Cloud API do WhatsApp (POST /{versão}/{número}/messages), pelo número do
 * restaurante, com o HttpClient do Java: sem SDK, sem dependência nova. Liga com
 * app.messaging.provider=whatsapp.
 *
 * <p>Só mensagem de texto, a que vale dentro da janela de 24 horas (ADR 0016, seção 11). Fora dela, a
 * Meta recusa: o cliente vê que não deu, e os modelos pagos (com a aprovação da Meta) ficam para a
 * publicação. Nunca registra o telefone nem o texto (LGPD): só o status da Meta.
 */
@Component
@ConditionalOnProperty(prefix = "app.messaging", name = "provider", havingValue = "whatsapp")
@EnableConfigurationProperties(WhatsAppProperties.class)
class WhatsAppCloudMessaging implements MessagingPort {

    private static final Logger log = LoggerFactory.getLogger(WhatsAppCloudMessaging.class);

    private final WhatsAppProperties properties;
    private final JsonMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    WhatsAppCloudMessaging(WhatsAppProperties properties, JsonMapper json) {
        this.properties = properties;
        this.json = json;
    }

    @Override
    public void send(EstablishmentId establishmentId, String phoneNumberId, PhoneNumber to, String text) {
        if (!properties.configured() || phoneNumberId == null) {
            throw new MessagingUnavailableException();
        }
        String body = json.writeValueAsString(Map.of(
                "messaging_product", "whatsapp",
                "recipient_type", "individual",
                "to", to.international(),
                "type", "text",
                "text", Map.of("preview_url", true, "body", text)));
        HttpRequest request = HttpRequest.newBuilder(properties.apiUrl()
                        .resolve("/" + properties.apiVersion() + "/" + phoneNumberId + "/messages"))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + properties.accessToken())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        try {
            HttpResponse<Void> response = http.send(request, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() / 100 != 2) {
                log.warn("Mensagem do WhatsApp recusada pela Meta: {}", response.statusCode());
                throw new MessagingUnavailableException();
            }
        } catch (IOException e) {
            log.warn("Mensagem do WhatsApp não enviada: a Meta não respondeu");
            throw new MessagingUnavailableException();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new MessagingUnavailableException();
        }
    }
}
