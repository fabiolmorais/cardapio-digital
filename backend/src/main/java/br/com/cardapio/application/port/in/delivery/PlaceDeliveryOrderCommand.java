package br.com.cardapio.application.port.in.delivery;

import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.customer.model.CustomerAddressId;
import br.com.cardapio.domain.delivery.model.DeliveryKind;
import br.com.cardapio.domain.order.model.OrderLine;

import java.util.List;
import java.util.Objects;

/**
 * "Enviar pedido" na sacola do delivery: para entregar num endereço salvo, ou para retirar no balcão.
 *
 * @param addressId      o endereço salvo da entrega; null na retirada
 * @param changeForCents para quanto levar troco, no dinheiro; null sem troco
 */
public record PlaceDeliveryOrderCommand(String slug, String sessionToken, DeliveryKind kind,
                                        CustomerAddressId addressId, List<OrderLine> lines, PaymentMethod payment,
                                        Long changeForCents) {

    public PlaceDeliveryOrderCommand {
        Objects.requireNonNull(kind);
        lines = List.copyOf(Objects.requireNonNull(lines));
    }
}
