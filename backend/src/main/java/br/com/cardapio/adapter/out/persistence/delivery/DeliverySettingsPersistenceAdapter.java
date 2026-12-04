package br.com.cardapio.adapter.out.persistence.delivery;

import br.com.cardapio.adapter.out.persistence.shared.EstablishmentFilter;
import br.com.cardapio.application.port.out.delivery.DeliverySettingsPort;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.delivery.model.DeliveryHours;
import br.com.cardapio.domain.delivery.model.DeliverySettings;
import br.com.cardapio.domain.delivery.model.DeliverySettingsId;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Component
class DeliverySettingsPersistenceAdapter implements DeliverySettingsPort {

    private final DeliverySettingsJpaRepository settings;
    private final DeliveryHoursJpaRepository hours;
    private final EstablishmentFilter establishmentFilter;

    DeliverySettingsPersistenceAdapter(DeliverySettingsJpaRepository settings, DeliveryHoursJpaRepository hours,
                                       EstablishmentFilter establishmentFilter) {
        this.settings = settings;
        this.hours = hours;
        this.establishmentFilter = establishmentFilter;
    }

    @Override
    public Optional<DeliverySettings> find(EstablishmentId establishmentId) {
        establishmentFilter.enable(establishmentId);
        return settings.findByEstablishmentId(establishmentId.value()).map(e -> {
            Set<PaymentMethod> pay = EnumSet.noneOf(PaymentMethod.class);
            if (e.isPayPix()) pay.add(PaymentMethod.PIX);
            if (e.isPayCard()) pay.add(PaymentMethod.CARD);
            if (e.isPayCash()) pay.add(PaymentMethod.CASH);
            var week = hours.findByEstablishmentIdOrderByDayOfWeekAscOpensAsc(establishmentId.value()).stream()
                    .map(h -> new DeliveryHours(DayOfWeek.of(h.getDayOfWeek()), h.getOpens(), h.getCloses()))
                    .toList();
            return new DeliverySettings(new DeliverySettingsId(e.getId()), establishmentId, e.isEnabled(),
                    e.isPaused(), e.getPickupAddress(), e.getPrepMinutes(), pay, e.isAutoAccept(),
                    e.isPayOnPickupKnownOnly(), e.isCourierAssembles(), week, e.getUpdatedAt());
        });
    }

    @Override
    public void save(DeliverySettings s) {
        establishmentFilter.enable(s.establishmentId());
        UUID establishmentId = s.establishmentId().value();
        settings.save(new DeliverySettingsJpaEntity(s.id().value(), establishmentId, s.enabled(), s.paused(),
                s.pickupAddress(), s.prepMinutes(), s.payOnPickup().contains(PaymentMethod.PIX),
                s.payOnPickup().contains(PaymentMethod.CARD), s.payOnPickup().contains(PaymentMethod.CASH),
                s.autoAccept(), s.payOnPickupKnownOnly(), s.courierAssembles(), s.updatedAt()));
        // Os horários são trocados inteiros: a tela manda a semana toda de uma vez.
        hours.deleteAllOf(establishmentId);
        hours.saveAll(s.hours().stream().map(h -> new DeliveryHoursJpaEntity(UUID.randomUUID(), establishmentId,
                (short) h.day().getValue(), h.opens(), h.closes())).toList());
    }
}
