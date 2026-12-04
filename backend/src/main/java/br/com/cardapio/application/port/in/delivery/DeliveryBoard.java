package br.com.cardapio.application.port.in.delivery;

import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.delivery.model.DeliveryDestination;
import br.com.cardapio.domain.delivery.model.DeliveryKind;
import br.com.cardapio.domain.delivery.model.DeliveryOrderId;
import br.com.cardapio.domain.delivery.model.DeliveryStatus;
import br.com.cardapio.domain.menu.model.ItemChoices;
import br.com.cardapio.domain.order.model.OrderItemStatus;

import java.time.Instant;
import java.util.List;

/**
 * O painel Delivery (desenho "Painel · Pedidos de delivery"): os pedidos andando, do mais antigo ao mais
 * novo, e quantos chegaram hoje.
 *
 * @param placedToday os pedidos que chegaram desde a meia-noite, no fuso do restaurante
 * @param enabled     o restaurante ligou o delivery (sem ele, o painel nem mostra a tela)
 * @param open        o link aceita pedidos agora (ligado, sem pausa e no horário)
 * @param paused      a equipe pausou os pedidos novos (a cozinha cheia, por exemplo)
 * @param prepMinutes o tempo de preparo padrão, que o aceite já traz escolhido
 */
public record DeliveryBoard(List<Order> orders, long placedToday, boolean enabled, boolean open, boolean paused, int prepMinutes) {

    public DeliveryBoard {
        orders = List.copyOf(orders);
    }

    /**
     * Um pedido no painel. A equipe vê o nome e o telefone do cliente (ADR 0016), para falar com ele.
     *
     * @param customerPhone  só números; null se o cliente foi anonimizado
     * @param finishedOrders quantos pedidos ele já buscou aqui (zero: "cliente novo")
     * @param readyBy        a previsão de ficar pronto, depois do aceite
     * @param destination    para onde entregar; null na retirada
     * @param totalCents     o que cobrar: os itens de agora mais a taxa de entrega
     */
    public record Order(DeliveryOrderId id, int number, DeliveryKind kind, DeliveryStatus status,
                        String customerName, String customerPhone, long finishedOrders, Instant placedAt,
                        Instant acceptedAt, Instant readyBy, Instant readyAt, Instant dispatchedAt, int prepMinutes,
                        PaymentMethod payment,
                        Long changeForCents, long deliveryFeeCents, DeliveryDestination destination,
                        long totalCents, List<Item> items) {

        public Order {
            items = List.copyOf(items);
        }
    }

    /** Um item, com o passo na cozinha ("2 de 3 itens prontos"). */
    public record Item(int quantity, String name, ItemChoices choices, String note, long unitPriceCents,
                       OrderItemStatus status) {
    }
}
