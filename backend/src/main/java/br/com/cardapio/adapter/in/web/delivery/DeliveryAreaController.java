package br.com.cardapio.adapter.in.web.delivery;

import br.com.cardapio.adapter.in.web.shared.AuthenticatedUser;
import br.com.cardapio.application.port.in.delivery.ManageDeliveryAreaUseCase;
import br.com.cardapio.application.port.in.delivery.UpdateDeliveryAreaCommand;
import br.com.cardapio.domain.shared.model.Money;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/** A entrega na tela "Delivery" da gestão: de onde o motoboy sai e as faixas de taxa (ADR 0016, D2.1). */
@RestController
@RequestMapping("/api/v1/delivery-settings/area")
@PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
@Tag(name = "Delivery", description = "Delivery e retirada")
@SecurityRequirement(name = "bearer")
class DeliveryAreaController {

    private final ManageDeliveryAreaUseCase areas;

    DeliveryAreaController(ManageDeliveryAreaUseCase areas) {
        this.areas = areas;
    }

    @Schema(name = "LocateRestaurantRequest")
    record LocateRequest(
            @Schema(requiredMode = REQUIRED, example = "Rua das Flores, 120, Centro, Campinas - SP")
            @NotBlank @Size(max = 200) String address
    ) {
    }

    @GetMapping
    @Operation(operationId = "getDeliveryArea", summary = "A entrega: o ponto de saída e as faixas (só retirada, se nunca mexeu)")
    @ApiResponse(responseCode = "200", description = "A área")
    DeliveryAreaBody get(@AuthenticationPrincipal Jwt jwt) {
        return DeliveryAreaBody.from(areas.get(AuthenticatedUser.from(jwt).establishmentId()));
    }

    @PutMapping
    @Operation(operationId = "updateDeliveryArea",
            summary = "Troca a entrega; mudar o ponto de saída recalcula as distâncias dos endereços")
    @ApiResponse(responseCode = "200", description = "Salva")
    @ApiResponse(responseCode = "400", description = "Entregar sem o ponto, sem faixa ou sem forma de pagamento; faixas repetidas",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    DeliveryAreaBody update(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody DeliveryAreaBody body) {
        return DeliveryAreaBody.from(areas.update(new UpdateDeliveryAreaCommand(
                AuthenticatedUser.from(jwt).establishmentId(), body.delivers(),
                body.origin() == null ? null : body.origin().toPoint(), body.toBands(),
                Money.ofCents(body.minimumOrderCents()), body.payOnDelivery())));
    }

    @PostMapping("/locate")
    @Operation(operationId = "locateRestaurant",
            summary = "O ponto aproximado do endereço do restaurante, para o pino começar perto (nada é salvo)")
    @ApiResponse(responseCode = "200", description = "O ponto")
    @ApiResponse(responseCode = "422", description = "Endereço não achado, ou o serviço de mapa indisponível",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    GeoPointBody locate(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody LocateRequest body) {
        return GeoPointBody.from(areas.locate(AuthenticatedUser.from(jwt).establishmentId(), body.address()));
    }
}
