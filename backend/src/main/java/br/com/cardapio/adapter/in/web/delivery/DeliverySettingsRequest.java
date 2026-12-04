package br.com.cardapio.adapter.in.web.delivery;

import br.com.cardapio.domain.call.model.PaymentMethod;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Set;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Schema(name = "DeliverySettingsRequest")
record DeliverySettingsRequest(
        @Schema(requiredMode = REQUIRED, description = "O delivery ligado: o link do cardápio aceita pedidos nos horários")
        boolean enabled,
        @Schema(description = "Onde o cliente busca o pedido; obrigatório para ligar", example = "Rua das Flores, 120")
        @Size(max = 200) String pickupAddress,
        @Schema(requiredMode = REQUIRED, description = "O tempo de preparo padrão, em minutos", example = "30")
        @Min(5) @Max(180) int prepMinutes,
        @Schema(requiredMode = REQUIRED, description = "As formas de pagamento aceitas na retirada")
        @NotNull Set<PaymentMethod> payOnPickup,
        @Schema(requiredMode = REQUIRED, description = "O pedido vai direto para a cozinha, com o tempo padrão")
        boolean autoAccept,
        @Schema(requiredMode = REQUIRED, description = "Pagar na retirada só quem já recebeu um pedido")
        boolean payOnPickupKnownOnly,
        @Schema(description = "O entregador monta a própria viagem pelo celular; sem o campo, fica como está")
        Boolean courierAssembles,
        @Schema(requiredMode = REQUIRED, description = "Os horários da semana, no relógio do restaurante")
        @NotNull @Size(max = 21) List<@Valid Hours> hours
) {

    private static final String TIME = "^([01]\\d|2[0-3]):[0-5]\\d$";

    @Schema(name = "DeliveryHours")
    record Hours(
            @Schema(requiredMode = REQUIRED) @NotNull DayOfWeek day,
            @Schema(requiredMode = REQUIRED, example = "18:00") @NotNull @Pattern(regexp = TIME) String opens,
            @Schema(requiredMode = REQUIRED, description = "Antes de abrir quer dizer que passa da meia-noite",
                    example = "23:30") @NotNull @Pattern(regexp = TIME) String closes
    ) {
    }
}
