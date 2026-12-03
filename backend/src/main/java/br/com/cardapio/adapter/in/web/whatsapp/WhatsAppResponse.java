package br.com.cardapio.adapter.in.web.whatsapp;

import br.com.cardapio.application.port.in.whatsapp.WhatsAppView;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Schema(name = "WhatsApp", description = "O WhatsApp do restaurante: o número conectado e a resposta automática")
record WhatsAppResponse(
        @Schema(requiredMode = REQUIRED) boolean connected,
        @Schema(description = "O número conectado, só dígitos com DDD; null sem conexão", example = "1134567890")
        String displayPhone,
        Instant connectedAt,
        @Schema(requiredMode = REQUIRED, description = "Responde à primeira mensagem com o link do cardápio")
        boolean autoReply,
        @Schema(requiredMode = REQUIRED, description = "O texto da resposta: o do restaurante ou o padrão")
        String replyText,
        @Schema(requiredMode = REQUIRED, description = "O restaurante escreveu o próprio texto") boolean customText,
        @Schema(description = "O link para divulgar (abre o WhatsApp com \"Quero ver o cardápio\"); null sem conexão",
                example = "https://wa.me/551134567890?text=Quero%20ver%20o%20card%C3%A1pio")
        String chatLink,
        @Schema(requiredMode = REQUIRED, description = "O link do cardápio de delivery, para divulgar sem o WhatsApp",
                example = "https://ohchefe.app.br/d/sakura-sushi")
        String menuLink
) {

    static WhatsAppResponse from(WhatsAppView v) {
        return new WhatsAppResponse(v.connected(), v.displayPhone(), v.connectedAt(), v.autoReply(), v.replyText(),
                v.customText(), v.chatLink(), v.menuLink());
    }
}
