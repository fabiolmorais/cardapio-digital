package br.com.cardapio.adapter.in.web.delivery;

import br.com.cardapio.domain.delivery.model.DeliveryOrder;
import br.com.cardapio.domain.delivery.model.DeliverySettings;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/** Os corpos do painel Delivery. */
final class DeliveryBoardRequests {

    private DeliveryBoardRequests() {
    }

    @Schema(name = "AcceptDeliveryOrderRequest")
    record Accept(
            @Schema(requiredMode = REQUIRED, description = "O tempo de preparo combinado, em minutos", example = "30")
            @NotNull @Min(DeliverySettings.MIN_PREP_MINUTES) @Max(DeliverySettings.MAX_PREP_MINUTES) Integer prepMinutes
    ) {
    }

    @Schema(name = "RefuseDeliveryOrderRequest")
    record Refuse(
            @Schema(requiredMode = REQUIRED, description = "O motivo, que o cliente lê", example = "Acabou o salmão por hoje.")
            @NotBlank @Size(max = DeliveryOrder.MAX_REASON) String reason
    ) {
    }

    @Schema(name = "PauseDeliveryRequest")
    record Pause(
            @Schema(requiredMode = REQUIRED, description = "Verdadeiro pausa os pedidos novos; falso retoma")
            @NotNull Boolean paused
    ) {
    }
}
