package br.com.cardapio.application.service.order;

import br.com.cardapio.application.port.out.menu.ProductPort;
import br.com.cardapio.application.port.out.order.ClosedTabView;
import br.com.cardapio.application.port.out.order.KitchenItemView;
import br.com.cardapio.application.port.out.order.OpenTabView;
import br.com.cardapio.application.port.out.order.OrderPort;
import br.com.cardapio.application.port.out.order.OrderSettingsPort;
import br.com.cardapio.application.port.out.order.OrderWithItems;
import br.com.cardapio.application.port.out.order.TabPaymentPort;
import br.com.cardapio.application.port.out.order.TabPort;
import br.com.cardapio.application.port.out.order.TabView;
import br.com.cardapio.application.port.out.order.WaitingOrderView;
import br.com.cardapio.application.port.shared.PageQuery;
import br.com.cardapio.application.port.shared.ResultPage;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.account.model.UserId;
import br.com.cardapio.domain.floor.model.DiningTableId;
import br.com.cardapio.domain.menu.model.MenuCategoryId;
import br.com.cardapio.domain.menu.model.Product;
import br.com.cardapio.domain.menu.model.ProductDetails;
import br.com.cardapio.domain.menu.model.ProductId;
import br.com.cardapio.domain.order.model.Order;
import br.com.cardapio.domain.order.model.OrderId;
import br.com.cardapio.domain.order.model.OrderItem;
import br.com.cardapio.domain.order.model.OrderItemId;
import br.com.cardapio.domain.order.model.OrderItemStatus;
import br.com.cardapio.domain.order.model.OrderSettings;
import br.com.cardapio.domain.order.model.OrderStatus;
import br.com.cardapio.domain.order.model.Tab;
import br.com.cardapio.domain.order.model.TabId;
import br.com.cardapio.domain.order.model.TabPayment;
import br.com.cardapio.domain.order.model.TabPeriod;
import br.com.cardapio.domain.shared.model.Money;
import br.com.cardapio.domain.tablesession.model.TableSessionId;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import br.com.cardapio.domain.order.model.TabStatus;
import br.com.cardapio.domain.order.model.ServiceDestination;

/**
 * O cardápio, as configurações, as comandas e os pedidos na memória, para os testes dos serviços
 * do pedido. Do cardápio, só o que o pedido usa; o resto lança UnsupportedOperationException.
 */
final class OrderFakes implements ProductPort, OrderSettingsPort, TabPort, OrderPort, TabPaymentPort {

    final Map<ProductId, Product> products = new LinkedHashMap<>();
    final Map<EstablishmentId, OrderSettings> settings = new HashMap<>();
    final Map<TabId, Tab> tabs = new LinkedHashMap<>();
    final Map<OrderId, Order> orders = new LinkedHashMap<>();
    final Map<OrderItemId, OrderItem> items = new LinkedHashMap<>();
    final List<TabPayment> payments = new ArrayList<>();
    final Map<UserId, String> staffNames = new HashMap<>();
    int locks;
    private final Map<EstablishmentId, Integer> counters = new HashMap<>();

    Product product(EstablishmentId establishmentId, String name, long priceCents, boolean available) {
        Product product = Product.create(establishmentId, MenuCategoryId.newId(),
                new ProductDetails(name, "", Money.ofCents(priceCents), null, false), available, products.size());
        products.put(product.id(), product);
        return product;
    }

    List<OrderItem> itemsOf(OrderId orderId) {
        return items.values().stream().filter(i -> i.orderId().equals(orderId)).toList();
    }

    // --- ProductPort
    @Override
    public List<Product> findActiveByIds(EstablishmentId establishmentId, Collection<ProductId> ids) {
        return products.values().stream()
                .filter(p -> p.establishmentId().equals(establishmentId) && p.active() && ids.contains(p.id()))
                .toList();
    }

    @Override
    public void save(Product product) { throw new UnsupportedOperationException(); }

    @Override
    public Optional<Product> find(EstablishmentId establishmentId, ProductId id) {
        throw new UnsupportedOperationException();
    }

    @Override
    public ResultPage<Product> search(EstablishmentId establishmentId, MenuCategoryId categoryId, String text,
                                      PageQuery page) {
        throw new UnsupportedOperationException();
    }

    @Override
    public List<Product> findActiveByCategory(EstablishmentId establishmentId, MenuCategoryId categoryId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int nextPosition(EstablishmentId establishmentId, MenuCategoryId categoryId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public long countActive(EstablishmentId establishmentId) { throw new UnsupportedOperationException(); }

    @Override
    public List<Product> findAllActive(EstablishmentId establishmentId) { throw new UnsupportedOperationException(); }

    // --- OrderSettingsPort
    @Override
    public Optional<OrderSettings> find(EstablishmentId establishmentId) {
        return Optional.ofNullable(settings.get(establishmentId));
    }

    @Override
    public void save(OrderSettings s) {
        settings.put(s.establishmentId(), s);
    }

    // --- TabPort
    @Override
    public Optional<Tab> findOpen(EstablishmentId establishmentId, DiningTableId tableId) {
        return tabs.values().stream().filter(t -> t.establishmentId().equals(establishmentId)
                && t.tableId().equals(tableId) && t.status().isOpen() && !t.atCounter()).findFirst();
    }

    @Override
    public void insertOffPremises(Tab tab) {
        tabs.put(tab.id(), tab);
    }

    @Override
    public boolean insertAtCounter(Tab tab) {
        String card = tab.guest().card();
        boolean taken = card != null && tabs.values().stream().anyMatch(t -> t.status().isOpen() && t.guest() != null
                && card.equalsIgnoreCase(t.guest().card()));
        if (taken) {
            return false;
        }
        tabs.put(tab.id(), tab);
        return true;
    }

    @Override
    public boolean saveGuest(Tab tab) {
        String card = tab.guest().card();
        boolean taken = card != null && tabs.values().stream().anyMatch(t -> !t.id().equals(tab.id())
                && t.status().isOpen() && t.guest() != null && card.equalsIgnoreCase(t.guest().card()));
        if (taken || !tabs.containsKey(tab.id())) {
            return false;
        }
        tabs.put(tab.id(), tab);
        return true;
    }

    @Override
    public ResultPage<OpenTabView> findOpenAtCounter(EstablishmentId establishmentId, DiningTableId counterId,
                                                     PageQuery page) {
        List<OpenTabView> found = tabs.values().stream()
                .filter(t -> t.establishmentId().equals(establishmentId) && t.status().isOpen() && t.atCounter()
                        && t.tableId().equals(counterId))
                .sorted(Comparator.comparing(Tab::openedAt))
                .map(t -> new OpenTabView(t, "Balcão", "Bar", Money.ZERO, 0))
                .toList();
        return new ResultPage<>(found, page.page(), page.size(), found.size());
    }

    @Override
    public boolean insertIfNoneOpen(Tab tab) {
        if (findOpen(tab.establishmentId(), tab.tableId()).isPresent()) {
            return false;
        }
        tabs.put(tab.id(), tab);
        return true;
    }

    @Override
    public boolean lockOpen(EstablishmentId establishmentId, TabId tabId) {
        locks++;
        Tab tab = tabs.get(tabId);
        return tab != null && tab.establishmentId().equals(establishmentId) && tab.status().isOpen();
    }

    // --- OrderPort
    @Override
    public Optional<Order> findByClientRequest(EstablishmentId establishmentId, UUID clientRequestId) {
        return orders.values().stream().filter(o -> o.establishmentId().equals(establishmentId)
                && clientRequestId.equals(o.clientRequestId())).findFirst();
    }

    @Override
    public Map<UserId, String> findStaffNames(EstablishmentId establishmentId, Set<UserId> ids) {
        Map<UserId, String> found = new HashMap<>(staffNames);
        found.keySet().retainAll(ids);
        return found;
    }

    @Override
    public int nextNumber(EstablishmentId establishmentId, Instant now) {
        return counters.merge(establishmentId, 1, Integer::sum);
    }

    @Override
    public void insert(Order order, List<OrderItem> orderItems) {
        orders.put(order.id(), order);
        orderItems.forEach(i -> items.put(i.id(), i));
    }

    @Override
    public long countPlacedBySessionAfter(EstablishmentId establishmentId, TableSessionId sessionId, Instant instant) {
        return orders.values().stream().filter(o -> o.establishmentId().equals(establishmentId)
                && o.placedBy(sessionId) && o.createdAt().isAfter(instant)).count();
    }

    @Override
    public List<OrderWithItems> findByTab(EstablishmentId establishmentId, TabId tabId) {
        List<OrderWithItems> found = new ArrayList<>();
        for (Order o : orders.values()) {
            if (o.establishmentId().equals(establishmentId) && o.tabId().equals(tabId)) {
                found.add(new OrderWithItems(o, itemsOf(o.id())));
            }
        }
        return found;
    }

    @Override
    public Map<OrderId, List<OrderItem>> findItemsOfOrders(EstablishmentId establishmentId,
                                                         Collection<OrderId> orderIds) {
        Map<OrderId, List<OrderItem>> found = new HashMap<>();
        for (OrderId id : orderIds) {
            List<OrderItem> of = itemsOf(id).stream().filter(i -> i.establishmentId().equals(establishmentId)).toList();
            if (!of.isEmpty()) {
                found.put(id, of);
            }
        }
        return found;
    }

    @Override
    public Optional<Order> findOrder(EstablishmentId establishmentId, OrderId id) {
        return Optional.ofNullable(orders.get(id)).filter(o -> o.establishmentId().equals(establishmentId));
    }

    @Override
    public Optional<OrderItem> findItem(EstablishmentId establishmentId, OrderItemId id) {
        return Optional.ofNullable(items.get(id)).filter(i -> i.establishmentId().equals(establishmentId));
    }

    @Override
    public boolean updateItem(OrderItem changed, OrderItemStatus expectedStatus) {
        OrderItem current = items.get(changed.id());
        if (current == null || current.status() != expectedStatus) {
            return false;
        }
        items.put(changed.id(), changed);
        return true;
    }

    @Override
    public boolean splitItem(OrderItem kept, OrderItem canceled, OrderItemStatus expectedStatus) {
        OrderItem current = items.get(kept.id());
        if (current == null || current.status() != expectedStatus
                || current.quantity() != kept.quantity() + canceled.quantity()) {
            return false;
        }
        items.put(kept.id(), kept);
        items.put(canceled.id(), canceled);
        return true;
    }

    // --- TabPaymentPort
    @Override
    public void add(TabPayment payment) {
        payments.add(payment);
    }

    @Override
    public List<TabPayment> findPayments(EstablishmentId establishmentId, TabId tabId) {
        return payments.stream()
                .filter(p -> p.establishmentId().equals(establishmentId) && p.tabId().equals(tabId))
                .toList();
    }

    @Override
    public boolean updateOrder(Order changed, OrderStatus expectedStatus) {
        Order current = orders.get(changed.id());
        if (current == null || current.status() != expectedStatus) {
            return false;
        }
        orders.put(changed.id(), changed);
        return true;
    }

    @Override
    public void cancelItemsOnTheWay(EstablishmentId establishmentId, OrderId orderId, UserId by, String reason,
                                    Instant now) {
        for (OrderItem i : itemsOf(orderId)) {
            if (i.status().isOnTheWay()) {
                items.put(i.id(), i.cancelByStaff(by, reason, now));
            }
        }
    }

    /** A mesa e o setor não existem aqui: a fila falsa mostra "?" no lugar deles. */
    @Override
    public ResultPage<KitchenItemView> findQueue(EstablishmentId establishmentId, Set<OrderItemStatus> statuses,
                                                 PageQuery page) {
        List<KitchenItemView> found = items.values().stream()
                .filter(i -> i.establishmentId().equals(establishmentId) && statuses.contains(i.status()))
                .filter(i -> orders.get(i.orderId()).status() == OrderStatus.SENT)
                .sorted(Comparator.comparing(OrderItem::createdAt))
                .map(i -> {
                    Order o = orders.get(i.orderId());
                    return new KitchenItemView(i, o.number(), o.tableId(), "?", "?");
                })
                .toList();
        return new ResultPage<>(found, page.page(), page.size(), found.size());
    }

    /** A fila dos passadores junta o tipo do rodízio da comanda: quem confere é o teste de integração. */
    @Override
    public ResultPage<KitchenItemView> findPassagemQueue(EstablishmentId establishmentId, PageQuery page) {
        throw new UnsupportedOperationException();
    }

    @Override
    public ResultPage<WaitingOrderView> findWaitingApproval(EstablishmentId establishmentId, PageQuery page) {
        List<WaitingOrderView> found = orders.values().stream()
                .filter(o -> o.establishmentId().equals(establishmentId)
                        && o.status() == OrderStatus.PENDING_APPROVAL)
                .map(o -> new WaitingOrderView(o, "?", "?", itemsOf(o.id())))
                .toList();
        return new ResultPage<>(found, page.page(), page.size(), found.size());
    }

    // --- TabPort (Guia 20)
    @Override
    public Optional<TabView> findView(EstablishmentId establishmentId, TabId tabId) {
        return Optional.ofNullable(tabs.get(tabId)).filter(t -> t.establishmentId().equals(establishmentId))
                .map(t -> new TabView(t, "?", "?"));
    }

    @Override
    public boolean close(Tab closed, ServiceDestination destination, UserId waiter) {
        Tab current = tabs.get(closed.id());
        if (current == null || !current.status().isOpen()) {
            return false;
        }
        tabs.put(closed.id(), closed);
        return true;
    }

    @Override
    public ResultPage<OpenTabView> findOpenTabs(EstablishmentId establishmentId, PageQuery page) {
        List<OpenTabView> found = tabs.values().stream()
                .filter(t -> t.establishmentId().equals(establishmentId) && t.status().isOpen())
                .map(t -> {
                    List<OrderItem> all = findByTab(establishmentId, t.id()).stream()
                            .flatMap(o -> o.items().stream()).toList();
                    int onTheWay = (int) all.stream().filter(i -> i.status().isOnTheWay()).count();
                    return new OpenTabView(t, "?", "?", Tab.totalOf(all), onTheWay);
                })
                .toList();
        return new ResultPage<>(found, page.page(), page.size(), found.size());
    }

    /** O histórico falso usa o dia em UTC (o fuso do restaurante é conferido no teste de integração). */
    @Override
    public ResultPage<ClosedTabView> findClosed(EstablishmentId establishmentId, TabPeriod period,
                                                DiningTableId tableId, PageQuery page) {
        List<ClosedTabView> found = tabs.values().stream()
                .filter(t -> t.establishmentId().equals(establishmentId) && !t.status().isOpen())
                .filter(t -> tableId == null || t.tableId().equals(tableId))
                .filter(t -> {
                    var day = t.closedAt().atZone(ZoneOffset.UTC).toLocalDate();
                    return !day.isBefore(period.from()) && !day.isAfter(period.to());
                })
                .sorted(Comparator.comparing(Tab::closedAt).reversed())
                .map(t -> new ClosedTabView(t.id(), "?", "?", t.openedAt(), t.closedAt(), t.total(),
                        t.paymentMethod(), null, t.guest() == null ? null : t.guest().name(),
                        t.guest() == null ? null : t.guest().card()))
                .toList();
        return new ResultPage<>(found, page.page(), page.size(), found.size());
    }

    @Override
    public boolean saveMoved(Tab tab) {
        Tab current = tabs.get(tab.id());
        if (current == null || !current.status().isOpen()) {
            return false;
        }
        boolean taken = !tab.atCounter() && tabs.values().stream().anyMatch(t -> !t.id().equals(tab.id())
                && t.status().isOpen() && !t.atCounter() && t.tableId().equals(tab.tableId()));
        if (taken) {
            return false;
        }
        tabs.put(tab.id(), tab);
        return true;
    }

    @Override
    public boolean markMerged(EstablishmentId establishmentId, TabId tabId, TabId into) {
        Tab t = tabs.get(tabId);
        if (t == null || !t.status().isOpen()) {
            return false;
        }
        tabs.put(tabId, new Tab(t.id(), t.establishmentId(), t.tableId(), TabStatus.MERGED, t.openedAt(), null, null,
                null, null, t.service(), null, t.channel(), t.guest()));
        return true;
    }

    @Override
    public void moveToTab(EstablishmentId establishmentId, TabId fromTab, TabId toTab, DiningTableId toTable) {
        orders.replaceAll((id, o) -> o.tabId().equals(fromTab)
                ? new Order(o.id(), o.establishmentId(), toTab, toTable, o.origin(), o.number(), o.status(),
                        o.createdAt(), o.approvedBy(), o.approvedAt(), o.clientRequestId(), o.duplicateConfirmed())
                : o);
    }

    @Override
    public void moveToTab(EstablishmentId establishmentId, TabId fromTab, TabId toTab) {
        payments.replaceAll(p -> p.tabId().equals(fromTab)
                ? new TabPayment(p.id(), p.establishmentId(), toTab, p.amount(), p.method(), p.receivedAt(),
                        p.receivedBy(), p.callId())
                : p);
    }

    /** Quem atendeu a mesa, para a regra "garçom que atendeu"; o teste diz quem é. */
    UserId topAttendant;

    @Override
    public boolean saveService(Tab tab) {
        Tab current = tabs.get(tab.id());
        if (current == null || !current.status().isOpen()) {
            return false;
        }
        tabs.put(tab.id(), current.withService(tab.service()));
        return true;
    }

    @Override
    public Optional<UserId> findTopAttendant(Tab tab) {
        return Optional.ofNullable(topAttendant);
    }
}
