package br.com.cardapio.application.service.delivery;

import br.com.cardapio.application.port.in.delivery.CourierDeliveries;
import br.com.cardapio.application.port.in.delivery.CourierDeliveriesUseCase;
import br.com.cardapio.application.port.in.delivery.DispatchDeliveryTripCommand;
import br.com.cardapio.application.port.in.delivery.DispatchDeliveryTripUseCase;
import br.com.cardapio.application.port.in.delivery.ManageDeliveryOrdersUseCase;
import br.com.cardapio.application.port.out.account.ActiveMembership;
import br.com.cardapio.application.port.out.account.LoadMembershipPort;
import br.com.cardapio.application.port.out.delivery.DeliveryBoardEntry;
import br.com.cardapio.application.port.out.delivery.DeliveryOrderPort;
import br.com.cardapio.application.port.out.delivery.DeliverySettingsPort;
import br.com.cardapio.application.port.out.delivery.DeliveryTripPort;
import br.com.cardapio.application.port.out.delivery.DeliveryTripView;
import br.com.cardapio.application.port.out.order.OrderPort;
import br.com.cardapio.domain.account.exception.TeamMemberNotFoundException;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.account.model.MembershipId;
import br.com.cardapio.domain.account.model.Role;
import br.com.cardapio.domain.account.model.UserId;
import br.com.cardapio.domain.delivery.exception.DeliveryOrderNotFoundException;
import br.com.cardapio.domain.delivery.exception.DeliveryOrderStateException;
import br.com.cardapio.domain.delivery.model.DeliveryDestination;
import br.com.cardapio.domain.delivery.model.DeliveryKind;
import br.com.cardapio.domain.delivery.model.DeliveryOrder;
import br.com.cardapio.domain.delivery.model.DeliveryOrderId;
import br.com.cardapio.domain.delivery.model.DeliverySettings;
import br.com.cardapio.domain.delivery.model.DeliveryStatus;
import br.com.cardapio.domain.delivery.model.DeliveryTripId;
import br.com.cardapio.domain.order.model.OrderId;
import br.com.cardapio.domain.order.model.OrderItem;
import br.com.cardapio.domain.order.model.Tab;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * O app do entregador (RF47, etapa D3.3). O entregador é o vínculo ativo de quem está logado neste
 * restaurante, com o papel de entregador; a saída e a entrega passam pelos mesmos passos do painel
 * (a viagem da D3.2 e o "Entregue" de um pedido), com o aviso ao cliente.
 */
public class CourierDeliveriesService implements CourierDeliveriesUseCase {

    private final LoadMembershipPort memberships;
    private final DeliveryTripPort trips;
    private final DeliveryOrderPort deliveryOrders;
    private final OrderPort orders;
    private final DeliverySettingsPort settings;
    private final DispatchDeliveryTripUseCase dispatch;
    private final ManageDeliveryOrdersUseCase manage;

    public CourierDeliveriesService(LoadMembershipPort memberships, DeliveryTripPort trips,
                                    DeliveryOrderPort deliveryOrders, OrderPort orders, DeliverySettingsPort settings,
                                    DispatchDeliveryTripUseCase dispatch, ManageDeliveryOrdersUseCase manage) {
        this.memberships = memberships;
        this.trips = trips;
        this.deliveryOrders = deliveryOrders;
        this.orders = orders;
        this.settings = settings;
        this.dispatch = dispatch;
        this.manage = manage;
    }

    @Override
    @Transactional(readOnly = true)
    public CourierDeliveries deliveries(EstablishmentId establishmentId, UserId courier) {
        MembershipId me = courierOf(establishmentId, courier);
        boolean canAssemble = assembles(establishmentId);
        Optional<DeliveryTripView> mine = tripOf(establishmentId, me);
        List<DeliveryBoardEntry> active = deliveryOrders.findActive(establishmentId);
        if (mine.isPresent()) {
            return new CourierDeliveries(toTrip(establishmentId, mine.get(), active), canAssemble, List.of());
        }
        // Os prontos do mais antigo ao mais novo: a ordem das paradas segue a escolha, nessa ordem.
        List<CourierDeliveries.Ready> ready = !canAssemble ? List.of() : active.stream()
                .filter(e -> e.order().kind() == DeliveryKind.DELIVERY && e.order().status() == DeliveryStatus.READY)
                .sorted(Comparator.comparing((DeliveryBoardEntry e) -> e.order().readyAt(),
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .map(e -> new CourierDeliveries.Ready(e.order().id(), e.number(), e.customerName(),
                        e.order().destination().address(), e.order().destination().distanceMeters(),
                        e.order().readyAt()))
                .toList();
        return new CourierDeliveries(null, canAssemble, ready);
    }

    @Override
    @Transactional
    public DeliveryTripId assemble(EstablishmentId establishmentId, UserId courier, List<DeliveryOrderId> stops) {
        MembershipId me = courierOf(establishmentId, courier);
        if (!assembles(establishmentId)) {
            throw new DeliveryOrderStateException("Neste restaurante, a equipe monta as viagens no painel");
        }
        return dispatch.dispatch(new DispatchDeliveryTripCommand(establishmentId, me, stops, courier));
    }

    @Override
    @Transactional
    public void deliver(EstablishmentId establishmentId, UserId courier, DeliveryOrderId stop) {
        MembershipId me = courierOf(establishmentId, courier);
        boolean mine = tripOf(establishmentId, me)
                .filter(view -> view.trip().stops().contains(stop))
                .isPresent();
        if (!mine) {
            // A parada de outro entregador (ou de outro restaurante) não existe para ele.
            throw new DeliveryOrderNotFoundException();
        }
        manage.deliver(establishmentId, stop, courier);
    }

    /** O vínculo ativo de entregador de quem está logado; desligado no meio do caminho, 404. */
    private MembershipId courierOf(EstablishmentId establishmentId, UserId courier) {
        return memberships.findActive(courier, establishmentId)
                .filter(m -> m.role() == Role.COURIER)
                .map(ActiveMembership::membershipId)
                .orElseThrow(TeamMemberNotFoundException::new);
    }

    private boolean assembles(EstablishmentId establishmentId) {
        return settings.find(establishmentId).map(DeliverySettings::courierAssembles).orElse(false);
    }

    private Optional<DeliveryTripView> tripOf(EstablishmentId establishmentId, MembershipId courier) {
        return trips.findOut(establishmentId).stream().filter(v -> v.trip().courierId().equals(courier)).findFirst();
    }

    private CourierDeliveries.Trip toTrip(EstablishmentId establishmentId, DeliveryTripView view,
                                          List<DeliveryBoardEntry> active) {
        Map<DeliveryOrderId, DeliveryBoardEntry> open = active.stream()
                .collect(Collectors.toMap(e -> e.order().id(), Function.identity(), (a, b) -> a));
        List<OrderId> orderIds = view.stops().stream()
                .map(s -> open.get(s.id()))
                .filter(java.util.Objects::nonNull)
                .map(e -> e.order().orderId())
                .toList();
        Map<OrderId, List<OrderItem>> items = orders.findItemsOfOrders(establishmentId, orderIds);
        return new CourierDeliveries.Trip(view.trip().id(), view.trip().dispatchedAt(), view.stops().stream()
                .map(s -> {
                    DeliveryBoardEntry entry = s.status() == DeliveryStatus.OUT_FOR_DELIVERY ? open.get(s.id()) : null;
                    if (entry == null) {
                        return new CourierDeliveries.Stop(s.id(), s.number(), s.customerName(), s.status(),
                                s.finishedAt(), null, null, null, null, null, null, 0);
                    }
                    DeliveryOrder o = entry.order();
                    DeliveryDestination to = o.destination();
                    List<OrderItem> now = items.getOrDefault(o.orderId(), List.of());
                    return new CourierDeliveries.Stop(s.id(), s.number(), s.customerName(), s.status(),
                            s.finishedAt(), entry.customerPhone(), to.address(), to.reference(), to.point(),
                            o.payment(), o.changeFor() == null ? null : o.changeFor().cents(),
                            o.amountDue(now.isEmpty() ? o.total() : Tab.totalOf(now)).cents());
                })
                .toList());
    }
}
