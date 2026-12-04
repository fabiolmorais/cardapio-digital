package br.com.cardapio.adapter.in.web.delivery;

import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.delivery.model.DeliveryHours;
import br.com.cardapio.domain.delivery.model.DeliverySettings;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Schema(name = "DeliverySettings")
record DeliverySettingsResponse(
        @Schema(requiredMode = REQUIRED) boolean enabled,
        @Schema(requiredMode = REQUIRED, description = "Ligado, mas sem aceitar pedidos novos agora") boolean paused,
        @Schema(description = "Onde o cliente busca o pedido") String pickupAddress,
        @Schema(requiredMode = REQUIRED) int prepMinutes,
        @Schema(requiredMode = REQUIRED) List<PaymentMethod> payOnPickup,
        @Schema(requiredMode = REQUIRED) boolean autoAccept,
        @Schema(requiredMode = REQUIRED) boolean payOnPickupKnownOnly,
        @Schema(requiredMode = REQUIRED, description = "O entregador monta a própria viagem pelo celular")
        boolean courierAssembles,
        @Schema(requiredMode = REQUIRED) List<DeliverySettingsRequest.Hours> hours
) {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    static DeliverySettingsResponse from(DeliverySettings s) {
        return new DeliverySettingsResponse(s.enabled(), s.paused(), s.pickupAddress(), s.prepMinutes(),
                s.payOnPickup().stream().sorted().toList(), s.autoAccept(), s.payOnPickupKnownOnly(),
                s.courierAssembles(), s.hours().stream()
                        .sorted(Comparator.comparing(DeliveryHours::day).thenComparing(DeliveryHours::opens))
                        .map(h -> new DeliverySettingsRequest.Hours(h.day(), h.opens().format(HH_MM),
                                h.closes().format(HH_MM)))
                        .toList());
    }
}
