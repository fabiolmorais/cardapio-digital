package br.com.cardapio.adapter.in.web.delivery;

import br.com.cardapio.adapter.in.web.shared.AuthenticatedUser;
import br.com.cardapio.application.port.in.delivery.ManageDeliveryOrdersUseCase;
import br.com.cardapio.domain.delivery.model.DeliveryOrderId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * O painel Delivery (desenho "Painel · Pedidos de delivery"): os pedidos andando, aceitar com o tempo de
 * preparo, recusar com o motivo, entregar a retirada e pausar os pedidos novos. Quem atende o salão
 * responde; a cozinha recebe o pedido depois do aceite, pela tela dela.
 */
@RestController
@Tag(name = "Delivery", description = "Os pedidos de delivery e de retirada, no painel da equipe")
@SecurityRequirement(name = "bearer")
class DeliveryBoardController {

    private final ManageDeliveryOrdersUseCase manage;

    DeliveryBoardController(ManageDeliveryOrdersUseCase manage) {
        this.manage = manage;
    }

    @GetMapping("/api/v1/delivery-orders")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER', 'STAFF')")
    @Operation(operationId = "getDeliveryBoard",
            summary = "Os pedidos andando (recebidos, em preparo e prontos), com o cliente, e se o link aceita pedidos")
    @ApiResponse(responseCode = "200", description = "O painel")
    DeliveryBoardResponse board(@AuthenticationPrincipal Jwt jwt) {
        return DeliveryBoardResponse.from(manage.board(AuthenticatedUser.from(jwt).establishmentId()));
    }

    @PostMapping("/api/v1/delivery-orders/{id}/accept")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER', 'STAFF')")
    @Operation(operationId = "acceptDeliveryOrder", summary = "Aceita com o tempo de preparo: o pedido vai para a cozinha")
    @ApiResponse(responseCode = "204", description = "Aceito")
    @ApiResponse(responseCode = "404", description = "Não é um pedido deste restaurante",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Já foi respondido",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    ResponseEntity<Void> accept(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                @Valid @RequestBody DeliveryBoardRequests.Accept body) {
        var user = AuthenticatedUser.from(jwt);
        manage.accept(user.establishmentId(), new DeliveryOrderId(id), body.prepMinutes(), user.userId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/v1/delivery-orders/{id}/refuse")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER', 'STAFF')")
    @Operation(operationId = "refuseDeliveryOrder", summary = "Recusa com o motivo, que o cliente lê na página do pedido")
    @ApiResponse(responseCode = "204", description = "Recusado (os itens são cancelados e a comanda fecha zerada)")
    @ApiResponse(responseCode = "404", description = "Não é um pedido deste restaurante",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Já foi respondido",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    ResponseEntity<Void> refuse(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                @Valid @RequestBody DeliveryBoardRequests.Refuse body) {
        var user = AuthenticatedUser.from(jwt);
        manage.refuse(user.establishmentId(), new DeliveryOrderId(id), body.reason(), user.userId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/v1/delivery-orders/{id}/pickup")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER', 'STAFF')")
    @Operation(operationId = "pickUpDeliveryOrder",
            summary = "\"Recebi e entreguei ao cliente\": a retirada termina e a comanda fecha com o pagamento dele")
    @ApiResponse(responseCode = "204", description = "Retirado")
    @ApiResponse(responseCode = "404", description = "Não é um pedido deste restaurante",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Ainda não está pronto, ou já terminou",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    ResponseEntity<Void> pickUp(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        var user = AuthenticatedUser.from(jwt);
        manage.pickUp(user.establishmentId(), new DeliveryOrderId(id), user.userId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/v1/delivery-orders/{id}/dispatch")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER', 'STAFF')")
    @Operation(operationId = "dispatchDeliveryOrder",
            summary = "\"Saiu para entrega\": o pedido pronto sai com o motoboy, e o cliente é avisado")
    @ApiResponse(responseCode = "204", description = "Saiu")
    @ApiResponse(responseCode = "404", description = "Não é um pedido deste restaurante",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Não é de entrega, ainda não está pronto, ou já saiu",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    ResponseEntity<Void> dispatch(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        var user = AuthenticatedUser.from(jwt);
        manage.dispatch(user.establishmentId(), new DeliveryOrderId(id), user.userId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/v1/delivery-orders/{id}/deliver")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER', 'STAFF')")
    @Operation(operationId = "deliverDeliveryOrder",
            summary = "\"Entregue\": a entrega termina e a comanda fecha com o pagamento do cliente e a taxa")
    @ApiResponse(responseCode = "204", description = "Entregue")
    @ApiResponse(responseCode = "404", description = "Não é um pedido deste restaurante",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Ainda não saiu para a entrega, ou já terminou",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    ResponseEntity<Void> deliver(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        var user = AuthenticatedUser.from(jwt);
        manage.deliver(user.establishmentId(), new DeliveryOrderId(id), user.userId());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/api/v1/delivery-settings/paused")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER', 'STAFF')")
    @Operation(operationId = "pauseDelivery", summary = "Pausa (ou retoma) os pedidos novos do delivery")
    @ApiResponse(responseCode = "204", description = "Feito")
    @ApiResponse(responseCode = "422", description = "O delivery está desligado",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    ResponseEntity<Void> pause(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody DeliveryBoardRequests.Pause body) {
        manage.pause(AuthenticatedUser.from(jwt).establishmentId(), body.paused());
        return ResponseEntity.noContent().build();
    }
}
