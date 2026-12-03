package br.com.cardapio.adapter.in.web.delivery;

import br.com.cardapio.application.port.in.delivery.WhatsAppConfirmationStarted;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Schema(name = "WhatsAppConfirmation", description = "A mensagem pronta do \"Confirmar pelo WhatsApp\"")
record WhatsAppConfirmationResponse(
        @Schema(requiredMode = REQUIRED, description = "O segredo desta tela, para perguntar se a mensagem chegou")
        String pollToken,
        @Schema(requiredMode = REQUIRED, example = "Confirmar meu pedido no Sakura Sushi · código 4821") String message,
        @Schema(requiredMode = REQUIRED, description = "Abre a conversa com o restaurante e a mensagem pronta")
        String chatLink,
        @Schema(requiredMode = REQUIRED) Instant expiresAt
) {

    static WhatsAppConfirmationResponse from(WhatsAppConfirmationStarted s) {
        return new WhatsAppConfirmationResponse(s.pollToken(), s.message(), s.chatLink(), s.expiresAt());
    }
}
