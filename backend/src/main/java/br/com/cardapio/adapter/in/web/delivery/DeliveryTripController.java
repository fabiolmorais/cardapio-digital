package br.com.cardapio.adapter.in.web.delivery;

import br.com.cardapio.adapter.in.web.shared.AuthenticatedUser;
import br.com.cardapio.application.port.in.delivery.DispatchDeliveryTripCommand;
import br.com.cardapio.application.port.in.delivery.DispatchDeliveryTripUseCase;
import br.com.cardapio.domain.account.model.MembershipId;
import br.com.cardapio.domain.delivery.model.DeliveryOrderId;
import br.com.cardapio.domain.delivery.model.DeliveryTrip;
import br.com.cardapio.domain.delivery.model.DeliveryTripId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/**
 * A viagem do entregador (RF47, etapa D3.2; desenho "Painel · Montar a viagem do entregador"): a equipe
 * marca os pedidos prontos, escolhe quem leva e a ordem, e todos saem de uma vez.
 */
@RestController
@Tag(name = "Delivery", description = "Os pedidos de delivery e de retirada, no painel da equipe")
@SecurityRequirement(name = "bearer")
class DeliveryTripController {

    private final DispatchDeliveryTripUseCase dispatch;

    DeliveryTripController(DispatchDeliveryTripUseCase dispatch) {
        this.dispatch = dispatch;
    }

    @Schema(name = "DispatchDeliveryTripRequest")
    record DispatchRequest(
            @Schema(requiredMode = REQUIRED, description = "O entregador (o id dele na equipe)") @NotNull UUID courierId,
            @ArraySchema(arraySchema = @Schema(requiredMode = REQUIRED,
                    description = "Os pedidos prontos, na ordem das paradas"))
            @NotEmpty @Size(max = DeliveryTrip.MAX_STOPS) List<@NotNull UUID> stops
    ) {
    }

    @Schema(name = "DeliveryTripCreated")
    record Created(@Schema(requiredMode = REQUIRED) UUID id) {
    }

    @PostMapping("/api/v1/delivery-trips")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER', 'STAFF')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "dispatchDeliveryTrip",
            summary = "\"Sair para entrega\" com a viagem: os pedidos saem com o entregador, e cada cliente é avisado")
    @ApiResponse(responseCode = "201", description = "A viagem saiu")
    @ApiResponse(responseCode = "404", description = "O entregador ou um dos pedidos não é deste restaurante",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Um pedido não está pronto, não é de entrega, ou o entregador já está na rua",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "400", description = "Não é um entregador ativo, ou a lista de pedidos não vale",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    Created dispatch(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody DispatchRequest body) {
        var user = AuthenticatedUser.from(jwt);
        DeliveryTripId id = dispatch.dispatch(new DispatchDeliveryTripCommand(user.establishmentId(),
                new MembershipId(body.courierId()), body.stops().stream().map(DeliveryOrderId::new).toList(),
                user.userId()));
        return new Created(id.value());
    }
}
