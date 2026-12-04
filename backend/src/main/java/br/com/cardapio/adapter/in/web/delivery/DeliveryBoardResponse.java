package br.com.cardapio.adapter.in.web.delivery;

import br.com.cardapio.adapter.in.web.order.ChoicesResponse;
import br.com.cardapio.application.port.in.delivery.DeliveryBoard;
import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.delivery.model.DeliveryKind;
import br.com.cardapio.domain.delivery.model.DeliveryStatus;
import br.com.cardapio.domain.order.model.OrderItemStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Schema(name = "DeliveryBoard", description = "O painel Delivery: os pedidos andando, do mais antigo ao mais novo")
record DeliveryBoardResponse(
        @Schema(requiredMode = REQUIRED) List<Order> orders,
        @Schema(requiredMode = REQUIRED, description = "Pedidos que chegaram hoje", example = "5") long placedToday,
        @Schema(requiredMode = REQUIRED, description = "O restaurante ligou o delivery") boolean enabled,
        @Schema(requiredMode = REQUIRED, description = "O link aceita pedidos agora") boolean open,
        @Schema(requiredMode = REQUIRED, description = "A equipe pausou os pedidos novos") boolean paused,
        @Schema(requiredMode = REQUIRED, description = "O tempo de preparo padrão, em minutos", example = "30")
        int prepMinutes,
        @Schema(requiredMode = REQUIRED, description = "As viagens na rua, das mais antigas") List<Trip> trips,
        @Schema(requiredMode = REQUIRED, description = "Os entregadores ativos, por nome") List<Courier> couriers
) {

    @Schema(name = "DeliveryBoardTrip", description = "Uma viagem na rua: quem leva, quando saiu e as paradas na ordem")
    record Trip(
            @Schema(requiredMode = REQUIRED) UUID id,
            @Schema(requiredMode = REQUIRED) UUID courierId,
            @Schema(requiredMode = REQUIRED, example = "Diego") String courierName,
            @Schema(requiredMode = REQUIRED) Instant dispatchedAt,
            @Schema(requiredMode = REQUIRED) List<Stop> stops
    ) {
    }

    @Schema(name = "DeliveryBoardTripStop", description = "Uma parada da viagem")
    record Stop(
            @Schema(requiredMode = REQUIRED, description = "O pedido de delivery") UUID id,
            @Schema(requiredMode = REQUIRED, example = "21") int number,
            @Schema(requiredMode = REQUIRED, example = "Ana") String customerName,
            @Schema(requiredMode = REQUIRED) DeliveryStatus status,
            @Schema(description = "Quando foi entregue") Instant finishedAt
    ) {
    }

    @Schema(name = "DeliveryBoardCourier", description = "Um entregador da equipe")
    record Courier(
            @Schema(requiredMode = REQUIRED) UUID id,
            @Schema(requiredMode = REQUIRED, example = "Carlos") String name,
            @Schema(description = "A viagem em que está na rua; null se está no restaurante") UUID tripId
    ) {
    }

    @Schema(name = "DeliveryBoardOrder", description = "Um pedido de delivery ou de retirada. Preços em centavos")
    record Order(
            @Schema(requiredMode = REQUIRED) UUID id,
            @Schema(requiredMode = REQUIRED, example = "12") int number,
            @Schema(requiredMode = REQUIRED) DeliveryKind kind,
            @Schema(requiredMode = REQUIRED) DeliveryStatus status,
            @Schema(requiredMode = REQUIRED, example = "João") String customerName,
            @Schema(description = "O celular com DDD, só números; null se o cliente foi anonimizado",
                    example = "11987654321") String customerPhone,
            @Schema(requiredMode = REQUIRED, description = "Pedidos dele já retirados ou entregues aqui", example = "6")
            long finishedOrders,
            @Schema(requiredMode = REQUIRED) Instant placedAt,
            Instant acceptedAt,
            @Schema(description = "A previsão de ficar pronto, depois do aceite") Instant readyBy,
            @Schema(description = "Quando a cozinha terminou") Instant readyAt,
            @Schema(description = "Quando saiu para a entrega") Instant dispatchedAt,
            @Schema(requiredMode = REQUIRED, description = "O tempo de preparo combinado", example = "30")
            int prepMinutes,
            @Schema(requiredMode = REQUIRED) PaymentMethod payment,
            @Schema(example = "10000") Long changeForCents,
            @Schema(requiredMode = REQUIRED, description = "A taxa de entrega; 0 na retirada", example = "700")
            long deliveryFeeCents,
            @Schema(description = "Para onde entregar; null na retirada") Destination destination,
            @Schema(requiredMode = REQUIRED, description = "O que cobrar: os itens mais a taxa", example = "7380")
            long totalCents,
            @Schema(requiredMode = REQUIRED) List<Item> items
    ) {
    }

    @Schema(name = "DeliveryBoardDestination", description = "A cópia do endereço da entrega, de quando o pedido chegou")
    record Destination(
            @Schema(requiredMode = REQUIRED, example = "Rua de Teste 100, 1000, apto 31 - Centro, São Paulo/SP")
            String address,
            @Schema(example = "portão azul") String reference,
            @Schema(requiredMode = REQUIRED, description = "A distância pela rota, em metros", example = "2300")
            int distanceMeters
    ) {
    }

    @Schema(name = "DeliveryBoardItem")
    record Item(
            @Schema(requiredMode = REQUIRED, example = "1") int quantity,
            @Schema(requiredMode = REQUIRED, example = "Uramaki Filadélfia") String name,
            @Schema(requiredMode = REQUIRED) ChoicesResponse choices,
            @Schema(example = "sem cebolinha") String note,
            @Schema(requiredMode = REQUIRED, example = "3690") long unitPriceCents,
            @Schema(requiredMode = REQUIRED) OrderItemStatus status
    ) {
    }

    static DeliveryBoardResponse from(DeliveryBoard board) {
        return new DeliveryBoardResponse(board.orders().stream().map(o -> new Order(o.id().value(), o.number(),
                o.kind(), o.status(), o.customerName(), o.customerPhone(), o.finishedOrders(), o.placedAt(),
                o.acceptedAt(), o.readyBy(), o.readyAt(), o.dispatchedAt(), o.prepMinutes(), o.payment(), o.changeForCents(),
                o.deliveryFeeCents(), o.destination() == null ? null : new Destination(o.destination().address(),
                        o.destination().reference(), o.destination().distanceMeters()),
                o.totalCents(), o.items().stream().map(i -> new Item(i.quantity(), i.name(),
                        ChoicesResponse.from(i.choices()), i.note(), i.unitPriceCents(), i.status())).toList()))
                .toList(), board.placedToday(), board.enabled(), board.open(), board.paused(), board.prepMinutes(),
                board.trips().stream().map(t -> new Trip(t.id().value(), t.courierId().value(), t.courierName(),
                        t.dispatchedAt(), t.stops().stream().map(s -> new Stop(s.id().value(), s.number(),
                                s.customerName(), s.status(), s.finishedAt())).toList())).toList(),
                board.couriers().stream().map(c -> new Courier(c.id().value(), c.name(),
                        c.tripId() == null ? null : c.tripId().value())).toList());
    }
}
