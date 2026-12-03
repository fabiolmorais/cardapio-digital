package br.com.cardapio.adapter.in.web.delivery;

import io.swagger.v3.oas.annotations.media.Schema;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Schema(name = "PlacedDeliveryOrder", description = "O pedido enviado")
record PlacedDeliveryOrderResponse(
        @Schema(requiredMode = REQUIRED, description = "Abre a página do pedido: /p/{token}") String token,
        @Schema(requiredMode = REQUIRED, description = "O número para dizer no balcão", example = "12") int number
) {
}
