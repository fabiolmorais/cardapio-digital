package br.com.cardapio.application.port.in.delivery;

import br.com.cardapio.domain.brand.model.BrandColor;
import br.com.cardapio.domain.brand.model.Theme;
import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.delivery.model.DeliveryKind;
import br.com.cardapio.domain.delivery.model.DeliveryStatus;
import br.com.cardapio.domain.menu.model.ItemChoices;

import java.time.Instant;
import java.util.List;

/**
 * A página pública do pedido (/p/{token}, desenho "Delivery · Acompanhar"). Sem o nome nem o telefone do
 * cliente: quem tem o link vê só o pedido.
 *
 * @param readyBy        a previsão de ficar pronto, depois do aceite; null antes
 * @param pickupAddress  onde buscar, na retirada
 * @param changeForCents para quanto levar troco; null sem troco
 */
public record DeliveryOrderView(
        String establishmentName,
        BrandColor color,
        Theme theme,
        int number,
        DeliveryKind kind,
        DeliveryStatus status,
        Instant placedAt,
        Instant acceptedAt,
        Instant readyAt,
        Instant finishedAt,
        Instant refusedAt,
        String refusalReason,
        Instant readyBy,
        String pickupAddress,
        PaymentMethod payment,
        Long changeForCents,
        long totalCents,
        List<Item> items
) {

    public DeliveryOrderView {
        items = List.copyOf(items);
    }

    /** Um item do pedido, como foi enviado: o nome e o preço copiados do cardápio daquela hora. */
    public record Item(int quantity, String name, ItemChoices choices, String note, long unitPriceCents,
                       boolean canceled) {
    }
}
