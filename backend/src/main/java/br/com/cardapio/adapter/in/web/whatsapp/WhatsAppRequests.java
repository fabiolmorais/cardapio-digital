package br.com.cardapio.adapter.in.web.whatsapp;

import br.com.cardapio.domain.whatsapp.model.WhatsAppAccount;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

final class WhatsAppRequests {

    private WhatsAppRequests() {
    }

    @Schema(name = "WhatsAppAutoReplyRequest", description = "A resposta automática")
    record AutoReply(
            @Schema(requiredMode = REQUIRED) @NotNull Boolean autoReply,
            @Schema(description = "Vazio volta ao texto padrão. O link entra depois do primeiro parágrafo")
            @Size(max = WhatsAppAccount.REPLY_MAX) String replyText
    ) {
    }

    /** A conexão manual (só no desenvolvimento): o número de teste da Meta. */
    record Connect(
            @NotBlank @Pattern(regexp = "\\d{1,40}") String phoneNumberId,
            @NotBlank @Size(max = 20) String displayPhone
    ) {
    }

    /** Uma mensagem de cliente simulada (só com a caixa de saída local). */
    record Inbound(
            @NotBlank String phoneNumberId,
            @NotBlank @Size(max = 20) String from,
            @Size(max = 60) String name,
            @Size(max = 1000) String text
    ) {
    }
}
