package br.com.cardapio.application.service.delivery;

import br.com.cardapio.application.port.out.delivery.DeliveryOrderPort;
import br.com.cardapio.application.port.out.order.OrderPort;
import br.com.cardapio.application.port.out.realtime.EventPublisherPort;
import br.com.cardapio.domain.delivery.event.DeliveryOrderChanged;
import br.com.cardapio.domain.delivery.model.DeliveryOrder;
import br.com.cardapio.domain.delivery.model.DeliveryStatus;
import br.com.cardapio.domain.order.model.Order;
import br.com.cardapio.domain.order.model.OrderItem;

import java.time.Instant;
import java.util.List;

/**
 * O passo do pedido de delivery que vem da cozinha: quando o último item fica pronto (ou o que faltava é
 * cancelado), o pedido passa a "Pronto" sozinho, e o painel e a página do cliente mostram.
 */
public final class KitchenProgress {

    private KitchenProgress() {
    }

    /** Chamado pela cozinha depois de mudar um item. Para o pedido da mesa, não faz nada. */
    public static void afterItemChange(DeliveryOrderPort deliveryOrders, OrderPort orders, EventPublisherPort events,
                                       Order order, Instant now) {
        if (!order.fromDelivery()) {
            return;
        }
        deliveryOrders.findByOrder(order.establishmentId(), order.id())
                .filter(d -> d.status() == DeliveryStatus.ACCEPTED)
                .ifPresent(delivery -> {
                    List<OrderItem> items = orders.findItemsOfOrders(order.establishmentId(), List.of(order.id()))
                            .getOrDefault(order.id(), List.of());
                    if (!DeliveryOrder.kitchenDone(items)) {
                        return;
                    }
                    DeliveryOrder ready = delivery.markReady(now);
                    // Dois itens marcados juntos: só um grava o "pronto", e só ele avisa.
                    if (deliveryOrders.update(ready, DeliveryStatus.ACCEPTED)) {
                        events.publish(DeliveryOrderChanged.of(ready, now));
                    }
                });
    }
}
