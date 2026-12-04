package br.com.cardapio.adapter.in.web.delivery;

import br.com.cardapio.application.port.in.delivery.AddressQuote;
import br.com.cardapio.domain.customer.model.AddressLines;
import br.com.cardapio.domain.customer.model.PostalAddress;
import br.com.cardapio.domain.shared.model.PostalCode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/** O endereço de entrega no link do delivery (ADR 0016, seção 5): o que vai e o que volta. */
final class AddressBodies {

    private AddressBodies() {
    }

    @Schema(name = "DeliveryAddressLines", description = "O endereço escrito")
    record Lines(
            @Schema(requiredMode = REQUIRED, example = "01310-100") @NotBlank @Pattern(regexp = "^\\d{5}-?\\d{3}$")
            String postalCode,
            @Schema(requiredMode = REQUIRED, example = "Avenida Paulista") @NotBlank @Size(max = AddressLines.STREET_MAX)
            String street,
            @Schema(requiredMode = REQUIRED, description = "O número, ou S/N", example = "1000")
            @NotBlank @Size(max = AddressLines.NUMBER_MAX) String number,
            @Schema(example = "apto 31") @Size(max = AddressLines.COMPLEMENT_MAX) String complement,
            @Schema(requiredMode = REQUIRED, example = "Bela Vista") @NotBlank @Size(max = AddressLines.NEIGHBORHOOD_MAX)
            String neighborhood,
            @Schema(requiredMode = REQUIRED, example = "São Paulo") @NotBlank @Size(max = AddressLines.CITY_MAX)
            String city,
            @Schema(requiredMode = REQUIRED, example = "SP") @NotBlank @Pattern(regexp = "^[A-Za-z]{2}$") String state,
            @Schema(description = "Para o motoboy achar", example = "Portão azul")
            @Size(max = AddressLines.REFERENCE_MAX) String reference
    ) {

        AddressLines toLines() {
            return new AddressLines(new PostalCode(postalCode), street, number, complement, neighborhood, city, state,
                    reference);
        }

        static Lines from(AddressLines l) {
            return new Lines(l.postalCode().formatted(), l.street(), l.number(), l.complement(), l.neighborhood(),
                    l.city(), l.state(), l.reference());
        }
    }

    @Schema(name = "NewDeliveryAddressRequest")
    record NewAddress(
            @Schema(requiredMode = REQUIRED) @NotNull @Valid Lines address,
            @Schema(requiredMode = REQUIRED, description = "O ponto confirmado no mapa") @NotNull @Valid GeoPointBody pin
    ) {
    }

    @Schema(name = "PostalCodeAddress", description = "O que o CEP traz; rua e bairro vêm vazios no CEP de cidade inteira")
    record PostalCodeResponse(
            @Schema(requiredMode = REQUIRED, example = "01310-100") String postalCode,
            @Schema(requiredMode = REQUIRED, example = "Avenida Paulista") String street,
            @Schema(requiredMode = REQUIRED, example = "Bela Vista") String neighborhood,
            @Schema(requiredMode = REQUIRED, example = "São Paulo") String city,
            @Schema(requiredMode = REQUIRED, example = "SP") String state
    ) {

        static PostalCodeResponse from(PostalAddress a) {
            return new PostalCodeResponse(a.postalCode().formatted(), a.street(), a.neighborhood(), a.city(),
                    a.state());
        }
    }

    @Schema(name = "DeliveryAddress", description = "Um endereço salvo e se o restaurante entrega nele")
    record QuoteResponse(
            @Schema(requiredMode = REQUIRED) UUID id,
            @Schema(requiredMode = REQUIRED) Lines address,
            @Schema(requiredMode = REQUIRED, description = "Numa linha, para mostrar",
                    example = "Avenida Paulista, 1000, apto 31 - Bela Vista, São Paulo/SP") String oneLine,
            @Schema(description = "O ponto confirmado; vazio quando venceu (30 dias) e precisa confirmar de novo")
            GeoPointBody pin,
            @Schema(requiredMode = REQUIRED, description = """
                    DELIVERS entrega (com a taxa); OUT_OF_AREA longe demais; NEEDS_PIN confirmar o pino de novo;
                    NO_ROUTE sem caminho até o ponto; UNAVAILABLE o serviço de rotas não respondeu agora;
                    NOT_DELIVERING o restaurante não entrega (só retirada)""")
            AddressQuote.Status status,
            @Schema(description = "A distância pela rota, em metros", example = "3200") Integer distanceMeters,
            @Schema(description = "A taxa de entrega, em centavos; só em DELIVERS", example = "700") Long feeCents
    ) {

        static QuoteResponse from(AddressQuote q) {
            return new QuoteResponse(q.id().value(), Lines.from(q.lines()), q.lines().oneLine(),
                    GeoPointBody.from(q.pin()), q.status(), q.distanceMeters(),
                    q.fee() == null ? null : q.fee().cents());
        }
    }
}
