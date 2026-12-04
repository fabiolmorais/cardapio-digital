package br.com.cardapio.adapter.in.web.delivery;

import br.com.cardapio.adapter.in.web.floor.PublicTableResponse.PublicBrand;
import br.com.cardapio.adapter.in.web.menu.PublicMenuResponse;
import br.com.cardapio.application.port.in.delivery.Storefront;
import br.com.cardapio.domain.call.model.PaymentMethod;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Schema(name = "Storefront", description = "O link do delivery do restaurante: a marca, a retirada e o cardápio")
record StorefrontResponse(
        @Schema(requiredMode = REQUIRED, example = "Sakura Sushi") String establishmentName,
        @Schema(requiredMode = REQUIRED) PublicBrand brand,
        @Schema(requiredMode = REQUIRED, description = "Aceita pedidos agora") boolean open,
        @Schema(description = "Até que horas aceita pedidos hoje; null fechado", example = "23:00") String closesAt,
        @Schema(requiredMode = REQUIRED, example = "Rua das Flores, 120") String pickupAddress,
        @Schema(requiredMode = REQUIRED, description = "O tempo de preparo padrão, em minutos", example = "30")
        int prepMinutes,
        @Schema(requiredMode = REQUIRED, description = "As formas de pagamento aceitas na retirada")
        List<PaymentMethod> payOnPickup,
        @Schema(requiredMode = REQUIRED, description = "Pagar na retirada só quem já recebeu um pedido")
        boolean payOnPickupKnownOnly,
        @Schema(requiredMode = REQUIRED) PublicMenuResponse menu,
        @Schema(requiredMode = REQUIRED, description = "Produtos do cardápio que não vão no delivery (\"Só no salão\")")
        List<UUID> onlyInHouse,
        @Schema(requiredMode = REQUIRED, description = "O restaurante conectou o WhatsApp: dá para confirmar o celular por ele")
        boolean whatsapp,
        @Schema(requiredMode = REQUIRED, description = "O restaurante entrega, além da retirada")
        boolean delivers,
        @Schema(requiredMode = REQUIRED, description = "O valor mínimo dos itens para entregar, em centavos; 0 sem mínimo",
                example = "3000")
        long minimumOrderCents,
        @Schema(requiredMode = REQUIRED, description = "As formas de pagamento aceitas na entrega")
        List<PaymentMethod> payOnDelivery
) {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    static StorefrontResponse from(Storefront s) {
        return new StorefrontResponse(s.establishmentName(),
                PublicBrand.of(s.color(), s.theme(), s.logoUrls(), s.instagram(), null), s.open(),
                s.closesAt() == null ? null : s.closesAt().format(HH_MM), s.pickupAddress(), s.prepMinutes(),
                s.payOnPickup().stream().sorted().toList(), s.payOnPickupKnownOnly(),
                PublicMenuResponse.from(s.menu()),
                s.onlyInHouse().stream().map(id -> id.value()).sorted().toList(), s.whatsapp(), s.delivers(),
                s.minimumOrder().cents(), s.payOnDelivery().stream().sorted().toList());
    }
}
