package br.com.cardapio.application.service.delivery;

import br.com.cardapio.application.port.in.delivery.DeliveryBoard;
import br.com.cardapio.application.port.in.delivery.ManageDeliveryOrdersUseCase;
import br.com.cardapio.application.port.out.account.EstablishmentTimeZonePort;
import br.com.cardapio.application.port.out.delivery.DeliveryBoardEntry;
import br.com.cardapio.application.port.out.delivery.DeliveryOrderPort;
import br.com.cardapio.application.port.out.delivery.DeliverySettingsPort;
import br.com.cardapio.application.port.out.order.OrderPort;
import br.com.cardapio.application.port.out.order.OrderWithItems;
import br.com.cardapio.application.port.out.order.TabPort;
import br.com.cardapio.application.port.out.order.TabView;
import br.com.cardapio.application.port.out.realtime.EventPublisherPort;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.account.model.UserId;
import br.com.cardapio.domain.delivery.event.DeliveryOrderChanged;
import br.com.cardapio.domain.delivery.exception.DeliveryClosedException;
import br.com.cardapio.domain.delivery.exception.DeliveryOrderNotFoundException;
import br.com.cardapio.domain.delivery.exception.DeliveryOrderStateException;
import br.com.cardapio.domain.delivery.model.DeliveryOrder;
import br.com.cardapio.domain.delivery.model.DeliveryOrderId;
import br.com.cardapio.domain.delivery.model.DeliverySettings;
import br.com.cardapio.domain.delivery.model.DeliveryStatus;
import br.com.cardapio.domain.order.event.OrderChanged;
import br.com.cardapio.domain.order.event.TabClosed;
import br.com.cardapio.domain.order.model.Order;
import br.com.cardapio.domain.order.model.OrderId;
import br.com.cardapio.domain.order.model.OrderItem;
import br.com.cardapio.domain.order.model.OrderItemStatus;
import br.com.cardapio.domain.order.model.OrderStatus;
import br.com.cardapio.domain.order.model.Tab;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * O painel Delivery (ADR 0016, desenho "Painel · Pedidos de delivery"). O pedido de delivery anda junto
 * com o pedido da comanda: aceitar o manda para a cozinha (como a confirmação do garçom), recusar
 * cancela os itens, e a retirada fecha a comanda com a forma de pagamento que o cliente escolheu.
 *
 * Cada passo grava só se o pedido ainda estiver como foi lido: dois aparelhos respondendo ao mesmo
 * tempo, vale o primeiro, e o segundo recebe 409.
 */
public class ManageDeliveryOrdersService implements ManageDeliveryOrdersUseCase {

    private final DeliveryOrderPort deliveryOrders;
    private final OrderPort orders;
    private final TabPort tabs;
    private final DeliverySettingsPort settings;
    private final EstablishmentTimeZonePort timeZones;
    private final EventPublisherPort events;
    private final Clock clock;

    public ManageDeliveryOrdersService(DeliveryOrderPort deliveryOrders, OrderPort orders, TabPort tabs,
                                       DeliverySettingsPort settings, EstablishmentTimeZonePort timeZones,
                                       EventPublisherPort events, Clock clock) {
        this.deliveryOrders = deliveryOrders;
        this.orders = orders;
        this.tabs = tabs;
        this.settings = settings;
        this.timeZones = timeZones;
        this.events = events;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public DeliveryBoard board(EstablishmentId establishmentId) {
        List<DeliveryBoardEntry> active = deliveryOrders.findActive(establishmentId);
        // Os itens de todos os pedidos numa consulta só.
        Map<OrderId, List<OrderItem>> items = orders.findItemsOfOrders(establishmentId,
                active.stream().map(e -> e.order().orderId()).toList());
        var zone = timeZones.timeZoneOf(establishmentId);
        Instant now = clock.instant();
        Instant midnight = LocalDate.ofInstant(now, zone).atStartOfDay(zone).toInstant();
        DeliverySettings rules = rulesOf(establishmentId);
        return new DeliveryBoard(active.stream().map(e -> toBoard(e, items.getOrDefault(e.order().orderId(),
                List.of()))).toList(), deliveryOrders.countPlacedSince(establishmentId, midnight), rules.enabled(),
                rules.acceptsOrdersAt(LocalDateTime.ofInstant(now, zone)), rules.paused(), rules.prepMinutes());
    }

    @Override
    @Transactional
    public void pause(EstablishmentId establishmentId, boolean paused) {
        DeliverySettings rules = rulesOf(establishmentId);
        if (!rules.enabled()) {
            throw new DeliveryClosedException();
        }
        settings.save(rules.withPaused(paused, clock.instant()));
    }

    private DeliverySettings rulesOf(EstablishmentId establishmentId) {
        return settings.find(establishmentId).orElseGet(() -> DeliverySettings.defaults(establishmentId,
                clock.instant()));
    }

    private static DeliveryBoard.Order toBoard(DeliveryBoardEntry entry, List<OrderItem> items) {
        DeliveryOrder o = entry.order();
        return new DeliveryBoard.Order(o.id(), entry.number(), o.kind(), o.status(), entry.customerName(),
                entry.customerPhone(), entry.finishedOrders(), o.placedAt(), o.acceptedAt(), o.readyBy(), o.readyAt(),
                o.prepMinutes(), o.payment(), o.changeFor() == null ? null : o.changeFor().cents(),
                o.deliveryFee().cents(), o.destination(),
                // O total de agora: um item cancelado pela cozinha sai da conta; a taxa continua.
                (items.isEmpty() ? o.total() : Tab.totalOf(items)).plus(o.deliveryFee()).cents(), items.stream()
                        .map(i -> new DeliveryBoard.Item(i.quantity(), i.productName(), i.choices(), i.note(),
                                i.unitPrice().cents(), i.status()))
                        .toList());
    }

    @Override
    @Transactional
    public void accept(EstablishmentId establishmentId, DeliveryOrderId id, int prepMinutes, UserId by) {
        DeliveryOrder delivery = find(establishmentId, id);
        Instant now = clock.instant();
        DeliveryOrder accepted = delivery.accept(prepMinutes, now);
        save(accepted, delivery.status(), now);
        // O pedido da comanda vai para a cozinha (e para a impressão), como na confirmação do garçom.
        Order order = order(establishmentId, delivery);
        Order sent = order.approve(by, now);
        if (!orders.updateOrder(sent, OrderStatus.PENDING_APPROVAL)) {
            throw new DeliveryOrderStateException("Este pedido acabou de mudar. Atualize a tela.");
        }
        events.publish(new OrderChanged(establishmentId, sent.tableId(), sent.id(), sent.status(), now));
    }

    @Override
    @Transactional
    public void refuse(EstablishmentId establishmentId, DeliveryOrderId id, String reason, UserId by) {
        DeliveryOrder delivery = find(establishmentId, id);
        Instant now = clock.instant();
        DeliveryOrder refused = delivery.refuse(reason, now);
        save(refused, delivery.status(), now);
        Order order = order(establishmentId, delivery);
        Order rejected = order.reject(by, now);
        if (!orders.updateOrder(rejected, OrderStatus.PENDING_APPROVAL)) {
            throw new DeliveryOrderStateException("Este pedido acabou de mudar. Atualize a tela.");
        }
        orders.cancelItemsOnTheWay(establishmentId, order.id(), by, OrderItem.REFUSED_BY_RESTAURANT, now);
        // A comanda da retirada fecha zerada: não fica aberta para sempre, e não soma nas vendas.
        closeTab(establishmentId, delivery, by, now);
    }

    @Override
    @Transactional
    public void pickUp(EstablishmentId establishmentId, DeliveryOrderId id, UserId by) {
        DeliveryOrder delivery = find(establishmentId, id);
        Instant now = clock.instant();
        DeliveryOrder pickedUp = delivery.pickUp(now);
        save(pickedUp, delivery.status(), now);
        // O que estava pronto foi entregue ao cliente no balcão.
        for (OrderWithItems placed : orders.findByTab(establishmentId, delivery.tabId())) {
            for (OrderItem item : placed.items()) {
                if (item.status() == OrderItemStatus.READY
                        && !orders.updateItem(item.deliver(by, now), OrderItemStatus.READY)) {
                    throw new DeliveryOrderStateException("Este pedido acabou de mudar. Atualize a tela.");
                }
            }
        }
        closeTab(establishmentId, delivery, by, now);
    }

    /**
     * Fecha a comanda do pedido com a forma de pagamento que o cliente escolheu ao pedir. Sem taxa de
     * serviço: ela é do salão. Recusado, tudo cancelado, a conta é zero e não pede pagamento.
     */
    private void closeTab(EstablishmentId establishmentId, DeliveryOrder delivery, UserId by, Instant now) {
        TabView view = tabs.findView(establishmentId, delivery.tabId())
                .orElseThrow(DeliveryOrderNotFoundException::new);
        List<OrderItem> items = new ArrayList<>();
        orders.findByTab(establishmentId, delivery.tabId()).forEach(o -> items.addAll(o.items()));
        Tab closed = view.tab().close(by, delivery.payment(), items, now);
        if (!tabs.close(closed, null, null)) {
            throw new DeliveryOrderStateException("Este pedido acabou de mudar. Atualize a tela.");
        }
        events.publish(new TabClosed(establishmentId, closed.tableId(), closed.id(), now));
    }

    private DeliveryOrder find(EstablishmentId establishmentId, DeliveryOrderId id) {
        return deliveryOrders.findById(establishmentId, id).orElseThrow(DeliveryOrderNotFoundException::new);
    }

    private Order order(EstablishmentId establishmentId, DeliveryOrder delivery) {
        return orders.findOrder(establishmentId, delivery.orderId()).orElseThrow(DeliveryOrderNotFoundException::new);
    }

    private void save(DeliveryOrder changed, DeliveryStatus expected, Instant now) {
        if (!deliveryOrders.update(changed, expected)) {
            throw new DeliveryOrderStateException("Outra pessoa acabou de responder este pedido");
        }
        events.publish(DeliveryOrderChanged.of(changed, now));
    }
}
