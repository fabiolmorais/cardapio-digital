package br.com.cardapio.adapter.in.web.delivery;

import br.com.cardapio.application.port.in.delivery.CustomerView;
import io.swagger.v3.oas.annotations.media.Schema;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Schema(name = "DeliveryCustomer", description = "Quem está identificado neste celular, no link deste restaurante")
record DeliveryCustomerResponse(
        @Schema(requiredMode = REQUIRED, description = "false: o celular ainda não foi confirmado") boolean identified,
        @Schema(description = "null sem identificação", example = "João") String name,
        @Schema(description = "Só os 4 últimos números; null sem identificação", example = "(11) •••••-4321")
        String maskedPhone,
        @Schema(requiredMode = REQUIRED, description = "Já recebeu um pedido neste restaurante") boolean known
) {

    static final DeliveryCustomerResponse ANONYMOUS = new DeliveryCustomerResponse(false, null, null, false);

    static DeliveryCustomerResponse from(CustomerView c) {
        return new DeliveryCustomerResponse(true, c.name(), c.maskedPhone(), c.known());
    }
}
