package br.com.cardapio.adapter.out.realtime;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.call.event.CallChanged;
import br.com.cardapio.domain.delivery.event.DeliveryOrderChanged;
import br.com.cardapio.domain.delivery.model.DeliveryOrderId;
import br.com.cardapio.domain.delivery.model.DeliveryStatus;
import br.com.cardapio.domain.call.model.CallId;
import br.com.cardapio.domain.call.model.CallStatus;
import br.com.cardapio.domain.call.model.CallType;
import br.com.cardapio.domain.floor.model.DiningTableId;
import br.com.cardapio.domain.order.event.OrderChanged;
import br.com.cardapio.domain.order.event.TabClosed;
import br.com.cardapio.domain.order.event.CounterTabChanged;
import br.com.cardapio.domain.order.event.TabMoved;
import br.com.cardapio.domain.order.model.OrderId;
import br.com.cardapio.domain.order.model.OrderStatus;
import br.com.cardapio.domain.order.model.TabId;
import br.com.cardapio.domain.rating.event.LowRatingReceived;
import br.com.cardapio.domain.rating.model.RatingId;
import br.com.cardapio.domain.rodizio.event.RodizioChanged;
import br.com.cardapio.domain.shared.event.DomainEvent;
import br.com.cardapio.domain.tablesession.event.PhoneBlockChanged;
import br.com.cardapio.domain.tablesession.model.TableSessionId;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

/**
 * O evento como texto, para viajar pelo NOTIFY do Postgres entre as instâncias do back. Cada
 * tipo de evento tem a sua mensagem, com um "kind" que diz qual é. O limite do NOTIFY é 8000
 * bytes; as mensagens têm só ids e status, bem abaixo disso.
 */
@Component
class RealtimeMessages {

    /** O canal do LISTEN/NOTIFY. Um só para todos os restaurantes: quem filtra é o adaptador. */
    static final String CHANNEL = "realtime_events";

    private final JsonMapper json;

    RealtimeMessages(JsonMapper json) {
        this.json = json;
    }

    record CallChangedMessage(String kind, UUID establishmentId, UUID tableId, UUID callId, String type,
                              String status, Instant occurredAt) {
        static final String KIND = "CallChanged";
    }

    record OrderChangedMessage(String kind, UUID establishmentId, UUID tableId, UUID orderId, String status,
                               Instant occurredAt) {
        static final String KIND = "OrderChanged";
    }

    record TabClosedMessage(String kind, UUID establishmentId, UUID tableId, UUID tabId, Instant occurredAt) {
        static final String KIND = "TabClosed";
    }

    record RodizioChangedMessage(String kind, UUID establishmentId, UUID tableId, UUID tabId, Instant occurredAt) {
        static final String KIND = "RodizioChanged";
    }

    record PhoneBlockChangedMessage(String kind, UUID establishmentId, UUID tableId, UUID sessionId, boolean blocked,
                                    Instant occurredAt) {
        static final String KIND = "PhoneBlockChanged";
    }

    record TabMovedMessage(String kind, UUID establishmentId, UUID tableId, UUID fromTableId, UUID toTableId,
                           UUID tabId, Instant occurredAt) {
        static final String KIND = "TabMoved";
    }

    record CounterTabChangedMessage(String kind, UUID establishmentId, UUID tableId, UUID tabId,
                                    Instant occurredAt) {
        static final String KIND = "CounterTabChanged";
    }

    record LowRatingReceivedMessage(String kind, UUID establishmentId, UUID tableId, UUID ratingId, int stars,
                                    Instant occurredAt) {
        static final String KIND = "LowRatingReceived";
    }

    record DeliveryOrderChangedMessage(String kind, UUID establishmentId, UUID deliveryOrderId, String status,
                                       Instant occurredAt) {
        static final String KIND = "DeliveryOrderChanged";
    }

    String toJson(DomainEvent event) {
        Object message = switch (event) {
            case OrderChanged o -> new OrderChangedMessage(OrderChangedMessage.KIND, o.establishmentId().value(),
                    o.tableId().value(), o.orderId().value(), o.status().name(), o.occurredAt());
            case CallChanged c -> new CallChangedMessage(CallChangedMessage.KIND, c.establishmentId().value(),
                    c.tableId().value(), c.callId().value(), c.type().name(), c.status().name(), c.occurredAt());
            case TabClosed t -> new TabClosedMessage(TabClosedMessage.KIND, t.establishmentId().value(),
                    t.tableId().value(), t.tabId().value(), t.occurredAt());
            case RodizioChanged r -> new RodizioChangedMessage(RodizioChangedMessage.KIND, r.establishmentId().value(),
                    r.tableId().value(), r.tabId().value(), r.occurredAt());
            case PhoneBlockChanged p -> new PhoneBlockChangedMessage(PhoneBlockChangedMessage.KIND,
                    p.establishmentId().value(), p.tableId().value(), p.sessionId().value(), p.blocked(),
                    p.occurredAt());
            case TabMoved t -> new TabMovedMessage(TabMovedMessage.KIND, t.establishmentId().value(),
                    t.tableId().value(), t.fromTableId().value(), t.toTableId().value(), t.tabId().value(),
                    t.occurredAt());
            case CounterTabChanged c -> new CounterTabChangedMessage(CounterTabChangedMessage.KIND,
                    c.establishmentId().value(), c.tableId().value(), c.tabId().value(), c.occurredAt());
            case LowRatingReceived r -> new LowRatingReceivedMessage(LowRatingReceivedMessage.KIND,
                    r.establishmentId().value(), r.tableId().value(), r.ratingId().value(), r.stars(), r.occurredAt());
            case DeliveryOrderChanged d -> new DeliveryOrderChangedMessage(DeliveryOrderChangedMessage.KIND,
                    d.establishmentId().value(), d.deliveryOrderId().value(), d.status().name(), d.occurredAt());
            default -> throw new IllegalArgumentException("Evento sem mensagem de tempo real: " + event.getClass());
        };
        return json.writeValueAsString(message);
    }

    /** O evento de volta. Um "kind" desconhecido (de uma versão mais nova do back) vira IllegalArgumentException. */
    DomainEvent fromJson(String text) {
        JsonNode node = json.readTree(text);
        String kind = node.path("kind").asString();
        if (CallChangedMessage.KIND.equals(kind)) {
            CallChangedMessage m = json.treeToValue(node, CallChangedMessage.class);
            return new CallChanged(new EstablishmentId(m.establishmentId()), new DiningTableId(m.tableId()),
                    new CallId(m.callId()), CallType.valueOf(m.type()), CallStatus.valueOf(m.status()),
                    m.occurredAt());
        }
        if (OrderChangedMessage.KIND.equals(kind)) {
            OrderChangedMessage m = json.treeToValue(node, OrderChangedMessage.class);
            return new OrderChanged(new EstablishmentId(m.establishmentId()), new DiningTableId(m.tableId()),
                    new OrderId(m.orderId()), OrderStatus.valueOf(m.status()), m.occurredAt());
        }
        if (TabClosedMessage.KIND.equals(kind)) {
            TabClosedMessage m = json.treeToValue(node, TabClosedMessage.class);
            return new TabClosed(new EstablishmentId(m.establishmentId()), new DiningTableId(m.tableId()),
                    new TabId(m.tabId()), m.occurredAt());
        }
        if (RodizioChangedMessage.KIND.equals(kind)) {
            RodizioChangedMessage m = json.treeToValue(node, RodizioChangedMessage.class);
            return new RodizioChanged(new EstablishmentId(m.establishmentId()), new DiningTableId(m.tableId()),
                    new TabId(m.tabId()), m.occurredAt());
        }
        if (TabMovedMessage.KIND.equals(kind)) {
            TabMovedMessage m = json.treeToValue(node, TabMovedMessage.class);
            return new TabMoved(new EstablishmentId(m.establishmentId()), new DiningTableId(m.tableId()),
                    new DiningTableId(m.fromTableId()), new DiningTableId(m.toTableId()), new TabId(m.tabId()),
                    m.occurredAt());
        }
        if (PhoneBlockChangedMessage.KIND.equals(kind)) {
            PhoneBlockChangedMessage m = json.treeToValue(node, PhoneBlockChangedMessage.class);
            return new PhoneBlockChanged(new EstablishmentId(m.establishmentId()), new DiningTableId(m.tableId()),
                    new TableSessionId(m.sessionId()), m.blocked(), m.occurredAt());
        }
        if (CounterTabChangedMessage.KIND.equals(kind)) {
            CounterTabChangedMessage m = json.treeToValue(node, CounterTabChangedMessage.class);
            return new CounterTabChanged(new EstablishmentId(m.establishmentId()), new DiningTableId(m.tableId()),
                    new TabId(m.tabId()), m.occurredAt());
        }
        if (LowRatingReceivedMessage.KIND.equals(kind)) {
            LowRatingReceivedMessage m = json.treeToValue(node, LowRatingReceivedMessage.class);
            return new LowRatingReceived(new EstablishmentId(m.establishmentId()), new DiningTableId(m.tableId()),
                    new RatingId(m.ratingId()), m.stars(), m.occurredAt());
        }
        if (DeliveryOrderChangedMessage.KIND.equals(kind)) {
            DeliveryOrderChangedMessage m = json.treeToValue(node, DeliveryOrderChangedMessage.class);
            return new DeliveryOrderChanged(new EstablishmentId(m.establishmentId()),
                    new DeliveryOrderId(m.deliveryOrderId()), DeliveryStatus.valueOf(m.status()), m.occurredAt());
        }
        throw new IllegalArgumentException("Mensagem de tempo real desconhecida: " + kind);
    }
}
