package br.com.cardapio.adapter.in.web.delivery;

import br.com.cardapio.adapter.in.web.order.ChoicesResponse;
import br.com.cardapio.application.port.in.delivery.DeliveryOrderView;
import br.com.cardapio.domain.brand.model.Theme;
import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.delivery.model.DeliveryKind;
import br.com.cardapio.domain.delivery.model.DeliveryStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Schema(name = "DeliveryOrder", description = "A página pública do pedido de delivery ou de retirada. Preços em centavos")
record DeliveryOrderResponse(
        @Schema(requiredMode = REQUIRED, example = "Sakura Sushi") String establishmentName,
        @Schema(requiredMode = REQUIRED) Theme theme,
        @Schema(requiredMode = REQUIRED, description = "Fundo dos botões, com texto branco", example = "#CC3F1C")
        String primary,
        @Schema(requiredMode = REQUIRED, description = "Texto de destaque no tema em uso", example = "#FF8466")
        String accent,
        @Schema(requiredMode = REQUIRED, example = "12") int number,
        @Schema(requiredMode = REQUIRED) DeliveryKind kind,
        @Schema(requiredMode = REQUIRED) DeliveryStatus status,
        @Schema(requiredMode = REQUIRED) Instant placedAt,
        Instant acceptedAt,
        Instant readyAt,
        @Schema(description = "Quando foi entregue ou retirado") Instant finishedAt,
        Instant refusedAt,
        @Schema(description = "O motivo da recusa, escrito pelo restaurante") String refusalReason,
        @Schema(description = "A previsão de ficar pronto, depois do aceite") Instant readyBy,
        @Schema(description = "Onde buscar, na retirada") String pickupAddress,
        @Schema(requiredMode = REQUIRED) PaymentMethod payment,
        Long changeForCents,
        @Schema(requiredMode = REQUIRED) long totalCents,
        @Schema(requiredMode = REQUIRED) List<Item> items
) {

    @Schema(name = "DeliveryOrderItem")
    record Item(
            @Schema(requiredMode = REQUIRED, example = "1") int quantity,
            @Schema(requiredMode = REQUIRED, example = "Uramaki Filadélfia") String name,
            @Schema(requiredMode = REQUIRED) ChoicesResponse choices,
            @Schema(example = "sem cebolinha") String note,
            @Schema(requiredMode = REQUIRED, example = "3690") long unitPriceCents,
            @Schema(requiredMode = REQUIRED, description = "O restaurante cancelou este item") boolean canceled
    ) {
    }

    static DeliveryOrderResponse from(DeliveryOrderView o) {
        String accent = o.theme() == Theme.DARK ? o.color().textOnDark() : o.color().textOnLight();
        return new DeliveryOrderResponse(o.establishmentName(), o.theme(), o.color().primary(), accent, o.number(),
                o.kind(), o.status(), o.placedAt(), o.acceptedAt(), o.readyAt(), o.finishedAt(), o.refusedAt(),
                o.refusalReason(), o.readyBy(), o.pickupAddress(), o.payment(), o.changeForCents(), o.totalCents(),
                o.items().stream().map(i -> new Item(i.quantity(), i.name(), ChoicesResponse.from(i.choices()),
                        i.note(), i.unitPriceCents(), i.canceled())).toList());
    }
}
