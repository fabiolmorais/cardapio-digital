package br.com.cardapio.adapter.in.web.delivery;

import br.com.cardapio.adapter.in.web.shared.AuthenticatedUser;
import br.com.cardapio.application.port.in.delivery.GetDeliverySettingsUseCase;
import br.com.cardapio.application.port.in.delivery.UpdateDeliverySettingsCommand;
import br.com.cardapio.application.port.in.delivery.UpdateDeliverySettingsUseCase;
import br.com.cardapio.domain.delivery.model.DeliveryHours;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalTime;

/** As configurações do delivery e da retirada (a tela "Delivery" da gestão, ADR 0016). */
@RestController
@RequestMapping("/api/v1/delivery-settings")
@PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
@Tag(name = "Delivery", description = "Delivery e retirada")
@SecurityRequirement(name = "bearer")
class DeliverySettingsController {

    private final GetDeliverySettingsUseCase getSettings;
    private final UpdateDeliverySettingsUseCase updateSettings;

    DeliverySettingsController(GetDeliverySettingsUseCase getSettings, UpdateDeliverySettingsUseCase updateSettings) {
        this.getSettings = getSettings;
        this.updateSettings = updateSettings;
    }

    @GetMapping
    @Operation(operationId = "getDeliverySettings",
            summary = "As configurações do delivery (os padrões, desligado, se nunca mudadas)")
    @ApiResponse(responseCode = "200", description = "As configurações")
    DeliverySettingsResponse get(@AuthenticationPrincipal Jwt jwt) {
        return DeliverySettingsResponse.from(getSettings.get(AuthenticatedUser.from(jwt).establishmentId()));
    }

    @PutMapping
    @Operation(operationId = "updateDeliverySettings", summary = "Troca as configurações do delivery")
    @ApiResponse(responseCode = "200", description = "Salvas")
    @ApiResponse(responseCode = "400", description = "Um valor inválido: endereço ou pagamento faltando para ligar, horários que se cruzam")
    DeliverySettingsResponse update(@AuthenticationPrincipal Jwt jwt,
                                    @Valid @RequestBody DeliverySettingsRequest body) {
        return DeliverySettingsResponse.from(updateSettings.update(new UpdateDeliverySettingsCommand(
                AuthenticatedUser.from(jwt).establishmentId(), body.enabled(), body.pickupAddress(),
                body.prepMinutes(), body.payOnPickup(), body.autoAccept(), body.payOnPickupKnownOnly(),
                body.courierAssembles(), body.hours().stream().map(h -> new DeliveryHours(h.day(), LocalTime.parse(h.opens()),
                        LocalTime.parse(h.closes()))).toList())));
    }
}
