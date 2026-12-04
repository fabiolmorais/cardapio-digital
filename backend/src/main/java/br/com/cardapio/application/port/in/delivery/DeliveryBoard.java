package br.com.cardapio.application.port.in.delivery;

import br.com.cardapio.domain.account.model.MembershipId;
import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.delivery.model.DeliveryDestination;
import br.com.cardapio.domain.delivery.model.DeliveryKind;
import br.com.cardapio.domain.delivery.model.DeliveryOrderId;
import br.com.cardapio.domain.delivery.model.DeliveryStatus;
import br.com.cardapio.domain.delivery.model.DeliveryTripId;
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
 * @param trips       as viagens na rua (a coluna "Na rua"), das mais antigas
 * @param couriers    os entregadores ativos, por nome, para montar a viagem
 */
public record DeliveryBoard(List<Order> orders, long placedToday, boolean enabled, boolean open, boolean paused,
                            int prepMinutes, List<Trip> trips, List<Courier> couriers) {

    public DeliveryBoard {
        orders = List.copyOf(orders);
        trips = List.copyOf(trips);
        couriers = List.copyOf(couriers);
    }

    /**
     * Uma viagem na rua: quem leva, quando saiu e as paradas na ordem (as entregues continuam, com a
     * hora; as outras estão também em {@link #orders()}, com o endereço e o que cobrar).
     */
    public record Trip(DeliveryTripId id, MembershipId courierId, String courierName, Instant dispatchedAt,
                       List<Stop> stops) {

        public Trip {
            stops = List.copyOf(stops);
        }
    }

    /** @param finishedAt quando foi entregue; null enquanto não */
    public record Stop(DeliveryOrderId id, int number, String customerName, DeliveryStatus status,
                       Instant finishedAt) {
    }

    /** Um entregador, e a viagem em que ele está na rua (null: no restaurante, livre para sair). */
    public record Courier(MembershipId id, String name, DeliveryTripId tripId) {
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
