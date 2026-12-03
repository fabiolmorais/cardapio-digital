package br.com.cardapio.application.port.in.delivery;

import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.order.model.OrderLine;

import java.util.List;
import java.util.Objects;

/**
 * "Enviar pedido" na sacola do delivery. Na D1.2, só a retirada.
 *
 * @param changeForCents para quanto levar troco, no dinheiro; null sem troco
 */
public record PlaceDeliveryOrderCommand(String slug, String sessionToken, List<OrderLine> lines,
                                        PaymentMethod payment, Long changeForCents) {

    public PlaceDeliveryOrderCommand {
        lines = List.copyOf(Objects.requireNonNull(lines));
    }
}
