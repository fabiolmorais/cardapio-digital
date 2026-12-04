package br.com.cardapio.adapter.in.web.delivery;

import br.com.cardapio.application.port.in.delivery.ConfirmPhoneByWhatsAppUseCase;
import br.com.cardapio.application.port.in.delivery.ConfirmPhoneCodeCommand;
import br.com.cardapio.application.port.in.delivery.CustomerSessionStarted;
import br.com.cardapio.application.port.in.delivery.GetStorefrontUseCase;
import br.com.cardapio.application.port.in.delivery.IdentifyCustomerUseCase;
import br.com.cardapio.application.port.in.delivery.PlaceDeliveryOrderCommand;
import br.com.cardapio.domain.customer.model.CustomerAddressId;
import br.com.cardapio.application.port.in.delivery.PlaceDeliveryOrderUseCase;
import br.com.cardapio.application.port.in.delivery.PlacedDeliveryOrder;
import br.com.cardapio.application.port.in.delivery.RequestPhoneCodeCommand;
import br.com.cardapio.adapter.in.web.order.PlaceOrderRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * O link do delivery do restaurante (ohchefe.app.br/{slug}/pedir): público, como a página da mesa. Quem
 * diz o restaurante é o slug; quem diz o cliente é o cookie do celular confirmado (ADR 0016, seção 3).
 */
@RestController
@RequestMapping(StorefrontController.PATH_PREFIX + "{slug}")
@Tag(name = "Delivery", description = "O link do delivery: cardápio, identificação pelo celular e pedido")
class StorefrontController {

    static final String PATH_PREFIX = "/api/v1/public/delivery/";

    private final GetStorefrontUseCase storefront;
    private final IdentifyCustomerUseCase identify;
    private final PlaceDeliveryOrderUseCase placeOrder;
    private final ConfirmPhoneByWhatsAppUseCase confirmByWhatsApp;
    private final DeliveryCustomerCookie cookie;

    StorefrontController(GetStorefrontUseCase storefront, IdentifyCustomerUseCase identify,
                         PlaceDeliveryOrderUseCase placeOrder, ConfirmPhoneByWhatsAppUseCase confirmByWhatsApp,
                         DeliveryCustomerCookie cookie) {
        this.storefront = storefront;
        this.identify = identify;
        this.placeOrder = placeOrder;
        this.confirmByWhatsApp = confirmByWhatsApp;
        this.cookie = cookie;
    }

    @GetMapping
    @Operation(operationId = "getStorefront",
            summary = "O link do delivery: a marca, se aceita pedidos agora, a retirada e o cardápio")
    @ApiResponse(responseCode = "200", description = "O restaurante")
    @ApiResponse(responseCode = "404", description = "Link inexistente, ou o restaurante não ligou o delivery",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    StorefrontResponse get(@PathVariable String slug) {
        return StorefrontResponse.from(storefront.get(slug));
    }

    @GetMapping("/customer")
    @Operation(operationId = "getDeliveryCustomer", summary = "Quem está identificado neste celular")
    @ApiResponse(responseCode = "200", description = "identified = false sem o cookie, com ele vencido ou de outro restaurante")
    DeliveryCustomerResponse customer(
            @PathVariable String slug,
            @CookieValue(name = DeliveryCustomerCookie.NAME, required = false) String sessionToken) {
        return identify.current(slug, sessionToken).map(DeliveryCustomerResponse::from)
                .orElse(DeliveryCustomerResponse.ANONYMOUS);
    }

    @DeleteMapping("/customer")
    @Operation(operationId = "forgetDeliveryCustomer", summary = "\"Não é você?\": este celular deixa de estar identificado")
    @ApiResponse(responseCode = "204", description = "O cookie sai")
    ResponseEntity<Void> forget(
            @PathVariable String slug,
            @CookieValue(name = DeliveryCustomerCookie.NAME, required = false) String sessionToken) {
        identify.forget(slug, sessionToken);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie.clear(slug).toString()).build();
    }

    @PostMapping("/phone-codes")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(operationId = "requestDeliveryPhoneCode",
            summary = "Manda o código de 6 números para o celular, em nome do restaurante")
    @ApiResponse(responseCode = "202", description = "Código enviado; vale por 10 minutos")
    @ApiResponse(responseCode = "422", description = "O envio de mensagens não está disponível",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "429", description = "Códigos demais para o celular ou para a rede",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    void requestCode(@PathVariable String slug, @Valid @RequestBody DeliveryRequests.RequestCode body) {
        identify.requestCode(new RequestPhoneCodeCommand(slug, body.phone(), body.name()));
    }

    @PostMapping("/phone-codes/confirm")
    @Operation(operationId = "confirmDeliveryPhoneCode",
            summary = "Confere o código: certo, o celular fica identificado por 90 dias (cookie delivery_customer)")
    @ApiResponse(responseCode = "200", description = "Celular confirmado; o cookie vai no Set-Cookie")
    @ApiResponse(responseCode = "422", description = "Código errado, vencido ou com tentativas demais",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    ResponseEntity<DeliveryCustomerResponse> confirmCode(@PathVariable String slug,
                                                         @Valid @RequestBody DeliveryRequests.ConfirmCode body) {
        return identified(slug, identify.confirmCode(new ConfirmPhoneCodeCommand(slug, body.phone(), body.code())));
    }

    @PostMapping("/customer-links")
    @Operation(operationId = "claimDeliveryCustomerLink",
            summary = "O link da resposta automática do WhatsApp: o celular fica identificado, sem código")
    @ApiResponse(responseCode = "200", description = "Celular identificado; o cookie vai no Set-Cookie")
    @ApiResponse(responseCode = "422", description = "Link usado ou vencido (12 horas)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    ResponseEntity<DeliveryCustomerResponse> claimLink(@PathVariable String slug,
                                                       @Valid @RequestBody DeliveryRequests.ClaimLink body) {
        return identified(slug, identify.claimLink(slug, body.token()));
    }

    @PostMapping("/whatsapp-confirmations")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "startWhatsAppConfirmation",
            summary = "\"Confirmar pelo WhatsApp\": a mensagem pronta, com o código, para o cliente mandar")
    @ApiResponse(responseCode = "201", description = "A mensagem e o link wa.me; vale por 10 minutos")
    @ApiResponse(responseCode = "422", description = "O restaurante não conectou o WhatsApp",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "429", description = "Pedidos demais para o celular ou para a rede",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    WhatsAppConfirmationResponse startWhatsAppConfirmation(
            @PathVariable String slug, @Valid @RequestBody DeliveryRequests.StartWhatsAppConfirmation body) {
        return WhatsAppConfirmationResponse.from(confirmByWhatsApp.start(slug, body.phone(), body.name()));
    }

    @PostMapping("/whatsapp-confirmations/poll")
    @Operation(operationId = "pollWhatsAppConfirmation",
            summary = "A mensagem chegou? Chegou, o celular fica identificado por 90 dias (uma vez só)")
    @ApiResponse(responseCode = "200", description = "confirmed = false enquanto espera; true com o cookie")
    @ApiResponse(responseCode = "422", description = "Venceu (10 minutos) ou já foi usada",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    ResponseEntity<WhatsAppConfirmationStatusResponse> pollWhatsAppConfirmation(
            @PathVariable String slug, @Valid @RequestBody DeliveryRequests.PollWhatsAppConfirmation body) {
        return confirmByWhatsApp.poll(slug, body.pollToken())
                .map(started -> ResponseEntity.ok()
                        .header(HttpHeaders.SET_COOKIE,
                                cookie.create(slug, started.token(), started.expiresAt()).toString())
                        .body(new WhatsAppConfirmationStatusResponse(true,
                                DeliveryCustomerResponse.from(started.customer()))))
                .orElseGet(() -> ResponseEntity.ok(new WhatsAppConfirmationStatusResponse(false, null)));
    }

    private ResponseEntity<DeliveryCustomerResponse> identified(String slug, CustomerSessionStarted started) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.create(slug, started.token(), started.expiresAt()).toString())
                .body(DeliveryCustomerResponse.from(started.customer()));
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "placeDeliveryOrder", summary = "Envia o pedido de entrega ou de retirada (o restaurante aceita depois)")
    @ApiResponse(responseCode = "201", description = "Pedido recebido")
    @ApiResponse(responseCode = "409", description = "Um item esgotou, saiu do cardápio ou é só do salão",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "O endereço não é deste cliente",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "Fechado agora, celular não confirmado, pagamento não aceito, "
            + "abaixo do pedido mínimo, fora da área ou o pino vencido",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    PlacedDeliveryOrderResponse place(
            @PathVariable String slug,
            @CookieValue(name = DeliveryCustomerCookie.NAME, required = false) String sessionToken,
            @Valid @RequestBody DeliveryRequests.PlaceOrder body) {
        PlacedDeliveryOrder placed = placeOrder.place(new PlaceDeliveryOrderCommand(slug, sessionToken,
                body.kind(), body.addressId() == null ? null : new CustomerAddressId(body.addressId()),
                body.items().stream().map(PlaceOrderRequest.Line::toLine).toList(), body.payment(),
                body.changeForCents()));
        return new PlacedDeliveryOrderResponse(placed.publicToken(), placed.number());
    }
}
