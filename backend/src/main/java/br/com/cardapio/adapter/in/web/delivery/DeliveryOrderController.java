package br.com.cardapio.adapter.in.web.delivery;

import br.com.cardapio.application.port.in.delivery.GetDeliveryOrderUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** A página pública do pedido (/p/{token}): o token aleatório é o acesso, como o QR Code da mesa. */
@RestController
@Tag(name = "Delivery", description = "O link do delivery: cardápio, identificação pelo celular e pedido")
class DeliveryOrderController {

    private final GetDeliveryOrderUseCase getOrder;

    DeliveryOrderController(GetDeliveryOrderUseCase getOrder) {
        this.getOrder = getOrder;
    }

    @GetMapping("/api/v1/public/delivery-orders/{token}")
    @Operation(operationId = "getDeliveryOrder", summary = "O pedido de delivery ou de retirada, para o cliente acompanhar")
    @ApiResponse(responseCode = "200", description = "O pedido")
    @ApiResponse(responseCode = "404", description = "Token inexistente",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    DeliveryOrderResponse get(@PathVariable String token) {
        return DeliveryOrderResponse.from(getOrder.get(token));
    }
}
