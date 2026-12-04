package br.com.cardapio.adapter.in.web.delivery;

import br.com.cardapio.application.port.in.delivery.CustomerAddressesUseCase;
import br.com.cardapio.domain.customer.model.CustomerAddressId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * O endereço de entrega no link do delivery (ADR 0016, seção 5; D2.1): o CEP traz a rua, o mapa
 * mostra o ponto, o cliente confirma o pino e o endereço fica salvo, com a taxa. Fora o CEP, tudo pede
 * o cookie do celular confirmado, e o cliente só vê os próprios endereços.
 */
@RestController
@RequestMapping(StorefrontController.PATH_PREFIX + "{slug}")
@Tag(name = "Delivery", description = "O link do delivery: cardápio, identificação pelo celular e pedido")
class StorefrontAddressController {

    private final CustomerAddressesUseCase addresses;

    StorefrontAddressController(CustomerAddressesUseCase addresses) {
        this.addresses = addresses;
    }

    @GetMapping("/postal-codes/{postalCode}")
    @Operation(operationId = "lookUpPostalCode", summary = "A rua, o bairro e a cidade de um CEP")
    @ApiResponse(responseCode = "200", description = "O endereço do CEP")
    @ApiResponse(responseCode = "400", description = "CEP com formato inválido",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "CEP inexistente, ou o serviço de CEP indisponível",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    AddressBodies.PostalCodeResponse postalCode(@PathVariable String slug, @PathVariable String postalCode) {
        return AddressBodies.PostalCodeResponse.from(addresses.lookUpPostalCode(slug, postalCode));
    }

    @GetMapping("/addresses")
    @Operation(operationId = "listDeliveryAddresses",
            summary = "Os endereços salvos do cliente, do usado por último, com a taxa de cada um")
    @ApiResponse(responseCode = "200", description = "Os endereços (até 10)")
    @ApiResponse(responseCode = "422", description = "Celular não confirmado",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    List<AddressBodies.QuoteResponse> list(
            @PathVariable String slug,
            @CookieValue(name = DeliveryCustomerCookie.NAME, required = false) String sessionToken) {
        return addresses.list(slug, sessionToken).stream().map(AddressBodies.QuoteResponse::from).toList();
    }

    @PostMapping("/addresses/locate")
    @Operation(operationId = "locateDeliveryAddress",
            summary = "O ponto aproximado do endereço, para o pino começar perto (nada é salvo)")
    @ApiResponse(responseCode = "200", description = "O ponto")
    @ApiResponse(responseCode = "422", description = "Endereço não achado, celular não confirmado ou o mapa indisponível",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    GeoPointBody locate(@PathVariable String slug,
                        @CookieValue(name = DeliveryCustomerCookie.NAME, required = false) String sessionToken,
                        @Valid @RequestBody AddressBodies.Lines body) {
        return GeoPointBody.from(addresses.locate(slug, sessionToken, body.toLines()));
    }

    @PostMapping("/addresses")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "addDeliveryAddress",
            summary = "Salva o endereço com o pino confirmado; a resposta diz se entrega e por quanto")
    @ApiResponse(responseCode = "201", description = "Salvo")
    @ApiResponse(responseCode = "422", description = "Celular não confirmado, ou 10 endereços salvos",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    AddressBodies.QuoteResponse add(@PathVariable String slug,
                                    @CookieValue(name = DeliveryCustomerCookie.NAME, required = false) String sessionToken,
                                    @Valid @RequestBody AddressBodies.NewAddress body) {
        return AddressBodies.QuoteResponse.from(addresses.add(slug, sessionToken, body.address().toLines(),
                body.pin().toPoint()));
    }

    @PutMapping("/addresses/{id}/pin")
    @Operation(operationId = "repinDeliveryAddress",
            summary = "Confirma o pino de novo (venceu, ou o cliente arrastou); a distância é recalculada")
    @ApiResponse(responseCode = "200", description = "Confirmado")
    @ApiResponse(responseCode = "404", description = "Endereço de outro cliente, removido ou inexistente",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    AddressBodies.QuoteResponse repin(@PathVariable String slug, @PathVariable UUID id,
                                      @CookieValue(name = DeliveryCustomerCookie.NAME, required = false)
                                      String sessionToken,
                                      @Valid @RequestBody GeoPointBody body) {
        return AddressBodies.QuoteResponse.from(addresses.repin(slug, sessionToken, new CustomerAddressId(id),
                body.toPoint()));
    }

    @DeleteMapping("/addresses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "removeDeliveryAddress", summary = "Tira o endereço da lista do cliente")
    @ApiResponse(responseCode = "204", description = "Removido")
    @ApiResponse(responseCode = "404", description = "Endereço de outro cliente, removido ou inexistente",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    void remove(@PathVariable String slug, @PathVariable UUID id,
                @CookieValue(name = DeliveryCustomerCookie.NAME, required = false) String sessionToken) {
        addresses.remove(slug, sessionToken, new CustomerAddressId(id));
    }
}
