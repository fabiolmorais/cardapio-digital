package br.com.cardapio.adapter.in.web.delivery;

import br.com.cardapio.adapter.in.web.shared.AuthenticatedUser;
import br.com.cardapio.application.port.in.delivery.CourierDeliveries;
import br.com.cardapio.application.port.in.delivery.CourierDeliveriesUseCase;
import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.delivery.model.DeliveryOrderId;
import br.com.cardapio.domain.delivery.model.DeliveryStatus;
import br.com.cardapio.domain.delivery.model.DeliveryTrip;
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
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/**
 * O app do entregador (RF47, etapa D3.3; desenhos "Entregador · Viagem em andamento" e "Entregador ·
 * Pedidos prontos"). Só o entregador logado, e só as entregas dele.
 */
@RestController
@Tag(name = "Entregador", description = "O app do entregador: a viagem dele e a entrega de cada parada")
@SecurityRequirement(name = "bearer")
class CourierController {

    private final CourierDeliveriesUseCase courier;

    CourierController(CourierDeliveriesUseCase courier) {
        this.courier = courier;
    }

    @Schema(name = "CourierDeliveries", description = "A viagem do entregador ou, sem viagem, os prontos que ele pode levar")
    record DeliveriesResponse(
            @Schema(description = "A viagem dele na rua; null se está no restaurante") Trip trip,
            @Schema(requiredMode = REQUIRED, description = "O restaurante deixa o entregador montar a viagem")
            boolean canAssemble,
            @Schema(requiredMode = REQUIRED, description = "Os pedidos prontos, do mais antigo; vazio com viagem")
            List<Ready> ready
    ) {
    }

    @Schema(name = "CourierTrip")
    record Trip(
            @Schema(requiredMode = REQUIRED) UUID id,
            @Schema(requiredMode = REQUIRED) Instant dispatchedAt,
            @Schema(requiredMode = REQUIRED, description = "As paradas, na ordem") List<Stop> stops
    ) {
    }

    @Schema(name = "CourierTripStop", description = "Uma parada. A entregue vem só com a hora; preços em centavos")
    record Stop(
            @Schema(requiredMode = REQUIRED, description = "O pedido de delivery") UUID id,
            @Schema(requiredMode = REQUIRED, example = "21") int number,
            @Schema(requiredMode = REQUIRED, example = "Ana") String customerName,
            @Schema(requiredMode = REQUIRED) DeliveryStatus status,
            @Schema(description = "Quando foi entregue") Instant finishedAt,
            @Schema(description = "O celular, só números, para ligar", example = "11987654321") String customerPhone,
            @Schema(example = "Avenida Paulista, 1000, apto 31 - Bela Vista, São Paulo/SP") String address,
            @Schema(example = "Portão azul") String reference,
            @Schema(description = "O pino, para abrir no mapa") Double latitude,
            Double longitude,
            PaymentMethod payment,
            @Schema(example = "10000") Long changeForCents,
            @Schema(requiredMode = REQUIRED, description = "O que cobrar: os itens mais a taxa", example = "5680")
            long totalCents
    ) {
    }

    @Schema(name = "CourierReadyOrder")
    record Ready(
            @Schema(requiredMode = REQUIRED) UUID id,
            @Schema(requiredMode = REQUIRED, example = "41") int number,
            @Schema(requiredMode = REQUIRED, example = "Rafael") String customerName,
            @Schema(requiredMode = REQUIRED) String address,
            @Schema(requiredMode = REQUIRED, example = "2100") int distanceMeters,
            Instant readyAt
    ) {
    }

    @Schema(name = "CourierAssembleRequest")
    record AssembleRequest(
            @ArraySchema(arraySchema = @Schema(requiredMode = REQUIRED, description = "Os pedidos, na ordem das paradas"))
            @NotEmpty @Size(max = DeliveryTrip.MAX_STOPS) List<@NotNull UUID> stops
    ) {
    }

    @Schema(name = "CourierTripCreated")
    record Created(@Schema(requiredMode = REQUIRED) UUID id) {
    }

    @GetMapping("/api/v1/courier/deliveries")
    @PreAuthorize("hasRole('COURIER')")
    @Operation(operationId = "getCourierDeliveries", summary = "A viagem do entregador logado, ou os prontos que ele pode levar")
    @ApiResponse(responseCode = "200", description = "As entregas dele")
    DeliveriesResponse deliveries(@AuthenticationPrincipal Jwt jwt) {
        var user = AuthenticatedUser.from(jwt);
        CourierDeliveries d = courier.deliveries(user.establishmentId(), user.userId());
        return new DeliveriesResponse(d.trip() == null ? null : new Trip(d.trip().id().value(),
                d.trip().dispatchedAt(), d.trip().stops().stream().map(s -> new Stop(s.id().value(), s.number(),
                        s.customerName(), s.status(), s.finishedAt(), s.customerPhone(), s.address(), s.reference(),
                        s.point() == null ? null : s.point().latitude(),
                        s.point() == null ? null : s.point().longitude(), s.payment(), s.changeForCents(),
                        s.totalCents())).toList()),
                d.canAssemble(), d.ready().stream().map(r -> new Ready(r.id().value(), r.number(), r.customerName(),
                        r.address(), r.distanceMeters(), r.readyAt())).toList());
    }

    @PostMapping("/api/v1/courier/trips")
    @PreAuthorize("hasRole('COURIER')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "assembleCourierTrip",
            summary = "O entregador sai com os pedidos que escolheu (se o restaurante deixa)")
    @ApiResponse(responseCode = "201", description = "A viagem saiu")
    @ApiResponse(responseCode = "404", description = "Um dos pedidos não é deste restaurante",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "A opção está desligada, ele já está na rua, ou um pedido não está mais pronto",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    Created assemble(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AssembleRequest body) {
        var user = AuthenticatedUser.from(jwt);
        return new Created(courier.assemble(user.establishmentId(), user.userId(),
                body.stops().stream().map(DeliveryOrderId::new).toList()).value());
    }

    @PostMapping("/api/v1/courier/stops/{id}/deliver")
    @PreAuthorize("hasRole('COURIER')")
    @Operation(operationId = "deliverCourierStop",
            summary = "\"Entregue\": a parada termina, a comanda fecha e o cliente é avisado")
    @ApiResponse(responseCode = "204", description = "Entregue")
    @ApiResponse(responseCode = "404", description = "Não é uma parada da viagem dele",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Já foi entregue",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    ResponseEntity<Void> deliver(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        var user = AuthenticatedUser.from(jwt);
        courier.deliver(user.establishmentId(), user.userId(), new DeliveryOrderId(id));
        return ResponseEntity.noContent().build();
    }
}
