package br.com.cardapio.application.service.delivery;

import br.com.cardapio.application.port.in.delivery.AddressQuote;
import br.com.cardapio.application.port.in.delivery.PlaceDeliveryOrderCommand;
import br.com.cardapio.application.port.in.delivery.PlaceDeliveryOrderUseCase;
import br.com.cardapio.application.port.in.delivery.PlacedDeliveryOrder;
import br.com.cardapio.application.port.out.account.EstablishmentTimeZonePort;
import br.com.cardapio.application.port.out.billing.DeliveryBillingPort;
import br.com.cardapio.application.port.out.customer.CustomerAddressPort;
import br.com.cardapio.application.port.out.customer.CustomerPort;
import br.com.cardapio.application.port.out.customer.CustomerSessionPort;
import br.com.cardapio.application.port.out.delivery.DeliveryAreaPort;
import br.com.cardapio.application.port.out.delivery.DeliveryOrderPort;
import br.com.cardapio.application.port.out.delivery.DeliveryPlacesPort;
import br.com.cardapio.application.port.out.delivery.DeliverySettingsPort;
import br.com.cardapio.application.port.out.delivery.StorefrontPort;
import br.com.cardapio.application.port.out.geo.RoutingPort;
import br.com.cardapio.application.port.out.menu.ProductOptionsPort;
import br.com.cardapio.application.port.out.menu.ProductPort;
import br.com.cardapio.application.port.out.order.OrderPort;
import br.com.cardapio.application.port.out.order.TabPort;
import br.com.cardapio.application.port.out.plan.SubscriptionPort;
import br.com.cardapio.application.port.out.realtime.EventPublisherPort;
import br.com.cardapio.application.port.out.security.RandomTokenGenerator;
import br.com.cardapio.application.service.order.OrderDraft;
import br.com.cardapio.application.service.plan.PlanAllowances;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.customer.exception.CustomerAddressNotFoundException;
import br.com.cardapio.domain.customer.exception.CustomerNotIdentifiedException;
import br.com.cardapio.domain.customer.exception.PinExpiredException;
import br.com.cardapio.domain.customer.model.Customer;
import br.com.cardapio.domain.customer.model.CustomerAddress;
import br.com.cardapio.domain.delivery.event.DeliveryOrderChanged;
import br.com.cardapio.domain.delivery.exception.DeliveryClosedException;
import br.com.cardapio.domain.delivery.exception.GeoServiceUnavailableException;
import br.com.cardapio.domain.delivery.exception.NotDeliverableException;
import br.com.cardapio.domain.delivery.exception.NotForDeliveryException;
import br.com.cardapio.domain.delivery.exception.PaymentNotAcceptedException;
import br.com.cardapio.domain.delivery.model.DeliveryArea;
import br.com.cardapio.domain.delivery.model.DeliveryDestination;
import br.com.cardapio.domain.delivery.model.DeliveryKind;
import br.com.cardapio.domain.delivery.model.DeliveryOrder;
import br.com.cardapio.domain.delivery.model.DeliverySettings;
import br.com.cardapio.domain.floor.model.DiningTableId;
import br.com.cardapio.domain.floor.model.TableKind;
import br.com.cardapio.domain.order.event.OrderChanged;
import br.com.cardapio.domain.order.exception.TooManyOrdersException;
import br.com.cardapio.domain.order.model.Order;
import br.com.cardapio.domain.order.model.OrderItem;
import br.com.cardapio.domain.order.model.OrderStatus;
import br.com.cardapio.domain.order.model.Tab;
import br.com.cardapio.domain.order.model.TabChannel;
import br.com.cardapio.domain.shared.exception.InvalidValueException;
import br.com.cardapio.domain.shared.model.Money;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

/**
 * "Enviar pedido" na sacola do delivery (desenho "Delivery · Sacola"; ADR 0016, seção 2): a retirada
 * pagando no balcão (D1.2) ou a entrega pagando ao motoboy (D2.2), com a taxa da faixa da distância e o
 * pedido mínimo. O pedido vira uma comanda com um pedido, no lugar Retirada ou Delivery, e fica
 * recebido: só vai para a cozinha quando o restaurante aceita, no painel Delivery (D1.3). Com o aceite
 * automático ligado, vai direto, com o tempo de preparo padrão.
 */
public class PlaceDeliveryOrderService implements PlaceDeliveryOrderUseCase {

    /** Pedidos do mesmo cliente em {@link #WINDOW}: um pedido de verdade é um envio; isto segura o trote. */
    public static final int MAX_PER_WINDOW = 3;
    public static final Duration WINDOW = Duration.ofMinutes(10);

    private final StorefrontPort storefronts;
    private final DeliverySettingsPort settings;
    private final EstablishmentTimeZonePort timeZones;
    private final SubscriptionPort subscriptions;
    private final CustomerSessionPort sessions;
    private final CustomerPort customers;
    private final DeliveryOrderPort deliveryOrders;
    private final DeliveryPlacesPort places;
    private final DeliveryAreaPort areas;
    private final CustomerAddressPort addresses;
    private final RoutingPort routing;
    private final ProductPort products;
    private final ProductOptionsPort productOptions;
    private final TabPort tabs;
    private final OrderPort orders;
    private final RandomTokenGenerator tokens;
    private final EventPublisherPort events;
    private final DeliveryBillingPort billing;
    private final Clock clock;

    public PlaceDeliveryOrderService(StorefrontPort storefronts, DeliverySettingsPort settings,
                                     EstablishmentTimeZonePort timeZones, SubscriptionPort subscriptions,
                                     CustomerSessionPort sessions, CustomerPort customers,
                                     DeliveryOrderPort deliveryOrders, DeliveryPlacesPort places,
                                     DeliveryAreaPort areas, CustomerAddressPort addresses, RoutingPort routing,
                                     ProductPort products, ProductOptionsPort productOptions, TabPort tabs,
                                     OrderPort orders, RandomTokenGenerator tokens, EventPublisherPort events,
                                     DeliveryBillingPort billing, Clock clock) {
        this.storefronts = storefronts;
        this.settings = settings;
        this.timeZones = timeZones;
        this.subscriptions = subscriptions;
        this.sessions = sessions;
        this.customers = customers;
        this.deliveryOrders = deliveryOrders;
        this.places = places;
        this.areas = areas;
        this.addresses = addresses;
        this.routing = routing;
        this.products = products;
        this.productOptions = productOptions;
        this.tabs = tabs;
        this.orders = orders;
        this.tokens = tokens;
        this.events = events;
        this.billing = billing;
        this.clock = clock;
    }

    @Override
    @Transactional
    public PlacedDeliveryOrder place(PlaceDeliveryOrderCommand command) {
        Instant now = clock.instant();
        Storefronts.Resolved found = Storefronts.resolve(storefronts, settings, command.slug());
        EstablishmentId establishmentId = found.establishmentId();
        DeliverySettings rules = found.settings();
        LocalDateTime local = LocalDateTime.ofInstant(now, timeZones.timeZoneOf(establishmentId));
        // Fatura do delivery vencida (ADR 0017): o link fica fechado até o pagamento.
        if (!rules.acceptsOrdersAt(local) || billing.hasOverdueInvoice(establishmentId, local.toLocalDate())) {
            throw new DeliveryClosedException();
        }
        PlanAllowances.requireServing(subscriptions, establishmentId, now);

        Customer customer = Customers.current(sessions, customers, establishmentId, command.sessionToken(), now)
                .orElseThrow(CustomerNotIdentifiedException::new);
        if (rules.payOnPickupKnownOnly() && !deliveryOrders.hasFinishedOrder(establishmentId, customer.id())) {
            throw new PaymentNotAcceptedException(
                    "Este restaurante aceita pagar na entrega ou na retirada só de quem já fez um pedido aqui antes");
        }
        if (deliveryOrders.countPlacedSince(establishmentId, customer.id(), now.minus(WINDOW)) >= MAX_PER_WINDOW) {
            throw new TooManyOrdersException();
        }

        // O cardápio de agora: o nome e o preço vêm daqui, nunca da sacola.
        OrderDraft.requireValidSize(command.lines());
        OrderDraft draft = OrderDraft.of(products, establishmentId, command.lines());
        draft.requireALaCarte();
        draft.menu().values().stream().filter(p -> !p.details().availableForDelivery()).findFirst()
                .ifPresent(p -> {
                    throw new NotForDeliveryException(p.details().name());
                });
        OrderDraft.Priced priced = draft.priced(productOptions, false);

        boolean delivery = command.kind() == DeliveryKind.DELIVERY;
        Destination destination = delivery ? destination(establishmentId, customer, command, now) : null;

        // Os lugares Delivery e Retirada são criados quando o restaurante liga o delivery (D1.2a).
        DiningTableId placeId = places.find(establishmentId, delivery ? TableKind.DELIVERY : TableKind.PICKUP)
                .orElseThrow(DeliveryClosedException::new);
        Tab tab = Tab.openOffPremises(establishmentId, placeId, delivery ? TabChannel.DELIVERY : TabChannel.PICKUP,
                customer.name(), now);
        tabs.insertOffPremises(tab);
        Order order = Order.placeForCustomer(establishmentId, tab.id(), placeId, customer.id(),
                orders.nextNumber(establishmentId, now), rules.autoAccept(), now);
        List<OrderItem> items = priced.items(order.id(), null, now);
        orders.insert(order, items);

        String token = tokens.generate();
        Money changeFor = command.changeForCents() == null ? null : Money.ofCents(command.changeForCents());
        DeliveryOrder placed = delivery
                ? DeliveryOrder.placeDelivery(establishmentId, tab.id(), order.id(), customer.id(), token,
                        command.payment(), changeFor, priced.total(), destination.quote().fee(),
                        destination.copy(), rules, destination.area(), now)
                : DeliveryOrder.placePickup(establishmentId, tab.id(), order.id(), customer.id(), token,
                        command.payment(), changeFor, priced.total(), rules, now);
        if (rules.autoAccept()) {
            placed = placed.accept(rules.prepMinutes(), now);
        }
        deliveryOrders.insert(placed);
        customers.save(customer.seen(customer.name(), now));
        if (delivery) {
            // O endereço usado sobe para o topo da lista do cliente.
            addresses.save(destination.address().withRouteDistance(destination.copy().distanceMeters()).usedAt(now));
        }
        // O painel Delivery toca e mostra o pedido; aceito sozinho, a cozinha também recebe.
        events.publish(DeliveryOrderChanged.of(placed, now));
        if (order.status() == OrderStatus.SENT) {
            events.publish(new OrderChanged(establishmentId, placeId, order.id(), order.status(), now));
        }
        return new PlacedDeliveryOrder(token, order.number());
    }

    /** O endereço da entrega, se o restaurante entrega nele agora, e por quanto. */
    private record Destination(DeliveryArea area, CustomerAddress address, AddressQuote quote) {

        DeliveryDestination copy() {
            return new DeliveryDestination(address.id(), address.lines().oneLine(), address.lines().reference(),
                    quote.pin(), quote.distanceMeters());
        }
    }

    private Destination destination(EstablishmentId establishmentId, Customer customer,
                                    PlaceDeliveryOrderCommand command, Instant now) {
        DeliveryArea area = areas.find(establishmentId).filter(DeliveryArea::delivers)
                .orElseThrow(() -> new NotDeliverableException("Este restaurante não está entregando agora: só retirada"));
        if (command.addressId() == null) {
            throw new InvalidValueException("Escolha o endereço da entrega");
        }
        CustomerAddress address = addresses.find(establishmentId, customer.id(), command.addressId())
                .orElseThrow(CustomerAddressNotFoundException::new);
        AddressQuote quote = AddressQuotes.quote(address, area, routing, addresses, now);
        return switch (quote.status()) {
            case DELIVERS -> new Destination(area, address, quote);
            case NEEDS_PIN -> throw new PinExpiredException();
            case UNAVAILABLE -> throw new GeoServiceUnavailableException();
            case NO_ROUTE -> throw new NotDeliverableException(
                    "Não achamos um caminho até este endereço: confira o ponto no mapa");
            case OUT_OF_AREA, NOT_DELIVERING -> throw new NotDeliverableException(
                    "Este endereço fica fora da área de entrega do restaurante");
        };
    }
}
