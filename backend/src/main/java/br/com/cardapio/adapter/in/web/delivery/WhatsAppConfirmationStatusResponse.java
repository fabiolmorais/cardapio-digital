package br.com.cardapio.adapter.in.web.delivery;

import io.swagger.v3.oas.annotations.media.Schema;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Schema(name = "WhatsAppConfirmationStatus", description = "Se a mensagem do cliente já chegou")
record WhatsAppConfirmationStatusResponse(
        @Schema(requiredMode = REQUIRED, description = "Chegou: o celular está identificado (o cookie vai junto)")
        boolean confirmed,
        @Schema(description = "Quem ficou identificado; null enquanto espera") DeliveryCustomerResponse customer
) {
}
