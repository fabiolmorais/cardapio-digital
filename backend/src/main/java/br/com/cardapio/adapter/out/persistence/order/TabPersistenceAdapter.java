package br.com.cardapio.adapter.out.persistence.order;

import br.com.cardapio.adapter.out.persistence.shared.EstablishmentFilter;
import br.com.cardapio.application.port.out.order.ClosedTabView;
import br.com.cardapio.application.port.out.order.OpenTabView;
import br.com.cardapio.application.port.out.order.TabPort;
import br.com.cardapio.application.port.out.order.TabView;
import br.com.cardapio.application.port.shared.PageQuery;
import br.com.cardapio.application.port.shared.ResultPage;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.account.model.UserId;
import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.floor.model.DiningTableId;
import br.com.cardapio.domain.order.model.CounterGuest;
import br.com.cardapio.domain.order.model.Tab;
import br.com.cardapio.domain.order.model.TabChannel;
import br.com.cardapio.domain.order.model.TabId;
import br.com.cardapio.domain.order.model.TabPeriod;
import br.com.cardapio.domain.order.model.TabStatus;
import br.com.cardapio.domain.shared.model.Money;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import br.com.cardapio.domain.order.model.ServiceCharge;
import br.com.cardapio.domain.order.model.ServiceDestination;

@Component
class TabPersistenceAdapter implements TabPort {

    private final TabJpaRepository tabs;
    private final EstablishmentFilter establishmentFilter;

    TabPersistenceAdapter(TabJpaRepository tabs, EstablishmentFilter establishmentFilter) {
        this.tabs = tabs;
        this.establishmentFilter = establishmentFilter;
    }

    @Override
    public Optional<Tab> findOpen(EstablishmentId establishmentId, DiningTableId tableId) {
        establishmentFilter.enable(establishmentId);
        return tabs.findOpen(establishmentId.value(), tableId.value()).map(TabPersistenceAdapter::toDomain);
    }

    @Override
    public boolean lockOpen(EstablishmentId establishmentId, TabId tabId) {
        establishmentFilter.enable(establishmentId);
        return tabs.lockOpen(tabId.value(), establishmentId.value()).isPresent();
    }

    @Override
    public boolean insertIfNoneOpen(Tab tab) {
        return tabs.insertIfNoneOpen(tab.id().value(), tab.establishmentId().value(), tab.tableId().value(),
                tab.openedAt()) == 1;
    }

    @Override
    public Optional<TabView> findView(EstablishmentId establishmentId, TabId tabId) {
        establishmentFilter.enable(establishmentId);
        return tabs.findView(tabId.value(), establishmentId.value())
                .map(r -> new TabView(toDomain(r.tab()), r.tableLabel(), r.sectorName()));
    }

    @Override
    public boolean close(Tab t, ServiceDestination destination, UserId waiter) {
        establishmentFilter.enable(t.establishmentId());
        ServiceCharge s = t.service();
        return tabs.close(t.id().value(), t.establishmentId().value(), t.closedAt(), t.closedBy().value(),
                t.total().cents(), t.paymentMethod() == null ? null : t.paymentMethod().name(),
                s == null ? null : s.percent(), s == null ? null : s.accepted(), customOf(s),
                t.serviceCharged() == null ? null : t.serviceCharged().cents(),
                s == null || destination == null ? null : destination.name(),
                waiter == null ? null : waiter.value()) == 1;
    }

    @Override
    public boolean saveService(Tab t) {
        ServiceCharge s = t.service();
        return tabs.saveService(t.id().value(), t.establishmentId().value(), s == null ? null : s.percent(),
                s == null ? null : s.accepted(), customOf(s)) == 1;
    }

    private static Long customOf(ServiceCharge s) {
        return s == null || s.custom() == null ? null : s.custom().cents();
    }

    @Override
    public Optional<UserId> findTopAttendant(Tab t) {
        return tabs.findTopAttendant(t.establishmentId().value(), t.id().value(), t.tableId().value(), t.openedAt())
                .map(UserId::new);
    }

    @Override
    public ResultPage<OpenTabView> findOpenTabs(EstablishmentId establishmentId, PageQuery page) {
        establishmentFilter.enable(establishmentId);
        Page<OpenTabRow> rows = tabs.findOpenTabs(establishmentId.value(), PageRequest.of(page.page(), page.size()));
        return new ResultPage<>(rows.map(r -> new OpenTabView(toDomain(r.tab()), r.tableLabel(), r.sectorName(),
                Money.ofCents(r.totalCents()), r.itemsOnTheWay().intValue())).getContent(), page.page(),
                page.size(), rows.getTotalElements());
    }

    @Override
    public ResultPage<OpenTabView> findOpenAtCounter(EstablishmentId establishmentId, DiningTableId counterId,
                                                     PageQuery page) {
        establishmentFilter.enable(establishmentId);
        Page<OpenTabRow> rows = tabs.findOpenAtCounter(establishmentId.value(), counterId.value(),
                PageRequest.of(page.page(), page.size()));
        return new ResultPage<>(rows.map(r -> new OpenTabView(toDomain(r.tab()), r.tableLabel(), r.sectorName(),
                Money.ofCents(r.totalCents()), r.itemsOnTheWay().intValue())).getContent(), page.page(),
                page.size(), rows.getTotalElements());
    }

    @Override
    public ResultPage<ClosedTabView> findClosed(EstablishmentId establishmentId, TabPeriod period,
                                                DiningTableId tableId, PageQuery page) {
        Page<ClosedTabRow> rows = tabs.findClosed(establishmentId.value(), period.from(), period.to(),
                tableId == null ? null : tableId.value(), PageRequest.of(page.page(), page.size()));
        return new ResultPage<>(rows.map(r -> new ClosedTabView(new TabId(r.getId()), r.getTableLabel(),
                r.getSectorName(), r.getOpenedAt(), r.getClosedAt(), Money.ofCents(r.getTotalCents()),
                r.getPaymentMethod() == null ? null : PaymentMethod.valueOf(r.getPaymentMethod()),
                r.getClosedByName(), r.getCustomerName(), r.getCardNumber())).getContent(), page.page(),
                page.size(), rows.getTotalElements());
    }

    private static Tab toDomain(TabJpaEntity e) {
        return new Tab(new TabId(e.getId()), new EstablishmentId(e.getEstablishmentId()),
                new DiningTableId(e.getTableId()), TabStatus.valueOf(e.getStatus()), e.getOpenedAt(),
                e.getClosedAt(), e.getClosedBy() == null ? null : new UserId(e.getClosedBy()),
                e.getTotalCents() == null ? null : Money.ofCents(e.getTotalCents()),
                e.getPaymentMethod() == null ? null : PaymentMethod.valueOf(e.getPaymentMethod()),
                e.getServicePercent() == null ? null : new ServiceCharge(e.getServicePercent(), e.getServiceAccepted(),
                        e.getServiceCustomCents() == null ? null : Money.ofCents(e.getServiceCustomCents())),
                e.getServiceCents() == null ? null : Money.ofCents(e.getServiceCents()),
                TabChannel.valueOf(e.getChannel()), e.getCustomerName() == null ? null
                        : new CounterGuest(e.getCustomerName(), e.getCardNumber()));
    }

    @Override
    public boolean insertAtCounter(Tab tab) {
        CounterGuest guest = tab.guest();
        try {
            return tabs.insertWithGuest(tab.id().value(), tab.establishmentId().value(), tab.tableId().value(),
                    tab.openedAt(), TabChannel.COUNTER.name(), guest.name(), guest.card()) == 1;
        } catch (DataIntegrityViolationException e) {
            // O cartão já está numa comanda aberta (índice tab_open_card_number_uq).
            return false;
        }
    }

    @Override
    public void insertOffPremises(Tab tab) {
        tabs.insertWithGuest(tab.id().value(), tab.establishmentId().value(), tab.tableId().value(), tab.openedAt(),
                tab.channel().name(), tab.guest().name(), null);
    }

    @Override
    public boolean saveGuest(Tab tab) {
        CounterGuest guest = tab.guest();
        try {
            return tabs.saveGuest(tab.id().value(), tab.establishmentId().value(), guest.name(), guest.card()) == 1;
        } catch (DataIntegrityViolationException e) {
            return false;
        }
    }

    @Override
    public boolean saveMoved(Tab t) {
        try {
            return tabs.saveMoved(t.id().value(), t.establishmentId().value(), t.tableId().value(), t.openedAt(),
                    t.channel().name()) == 1;
        } catch (DataIntegrityViolationException e) {
            // A mesa nova acabou de ganhar uma comanda aberta: o índice "uma aberta por mesa" recusou.
            return false;
        }
    }

    @Override
    public boolean markMerged(EstablishmentId establishmentId, TabId tabId, TabId into) {
        return tabs.markMerged(tabId.value(), establishmentId.value(), into.value()) == 1;
    }
}
