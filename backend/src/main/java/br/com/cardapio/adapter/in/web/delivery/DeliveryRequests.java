package br.com.cardapio.adapter.in.web.delivery;

import br.com.cardapio.adapter.in.web.order.PlaceOrderRequest.Line;
import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.delivery.model.DeliveryKind;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

/** Os corpos do link do delivery. */
final class DeliveryRequests {

    private DeliveryRequests() {
    }

    @Schema(name = "RequestPhoneCodeRequest", description = "O celular e o nome de quem vai pedir")
    record RequestCode(
            @Schema(requiredMode = REQUIRED, example = "(11) 98765-4321") @NotBlank @Size(max = 20) String phone,
            @Schema(requiredMode = REQUIRED, example = "João") @NotBlank @Size(max = 40) String name
    ) {
    }

    @Schema(name = "ConfirmPhoneCodeRequest", description = "O código de 6 números que chegou no celular")
    record ConfirmCode(
            @Schema(requiredMode = REQUIRED, example = "(11) 98765-4321") @NotBlank @Size(max = 20) String phone,
            @Schema(requiredMode = REQUIRED, example = "391827") @NotBlank @Pattern(regexp = "\\d{6}") String code
    ) {
    }

    @Schema(name = "PlaceDeliveryOrderRequest",
            description = "A sacola: entrega ou retirada, os itens (como no pedido da mesa) e o pagamento")
    record PlaceOrder(
            @Schema(requiredMode = REQUIRED, description = "Entregar no endereço ou retirar no balcão")
            @NotNull DeliveryKind kind,
            @Schema(description = "O endereço salvo da entrega; obrigatório na entrega") UUID addressId,
            @Schema(requiredMode = REQUIRED) @NotNull @Size(min = 1, max = 30)
            List<@NotNull @Valid Line> items,
            @Schema(requiredMode = REQUIRED, description = "Como vai pagar na entrega ou na retirada")
            @NotNull PaymentMethod payment,
            @Schema(description = "Para quanto levar troco, em centavos (só no dinheiro)", example = "10000")
            @Min(1) @Max(10_000_000) Long changeForCents
    ) {
    }

    @Schema(name = "ClaimCustomerLinkRequest", description = "O token do link da resposta automática do WhatsApp")
    record ClaimLink(
            @Schema(requiredMode = REQUIRED) @NotBlank @Size(max = 100) String token
    ) {
    }

    @Schema(name = "StartWhatsAppConfirmationRequest", description = "O celular e o nome, para a mensagem pronta")
    record StartWhatsAppConfirmation(
            @Schema(requiredMode = REQUIRED, example = "(11) 98765-4321") @NotBlank @Size(max = 20) String phone,
            @Schema(requiredMode = REQUIRED, example = "João") @NotBlank @Size(max = 40) String name
    ) {
    }

    @Schema(name = "PollWhatsAppConfirmationRequest", description = "O segredo que a tela recebeu ao começar")
    record PollWhatsAppConfirmation(
            @Schema(requiredMode = REQUIRED) @NotBlank @Size(max = 100) String pollToken
    ) {
    }
}
