package br.com.cardapio.domain.delivery.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.shared.exception.InvalidValueException;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static java.time.DayOfWeek.FRIDAY;
import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.SATURDAY;
import static java.time.DayOfWeek.SUNDAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeliverySettingsTest {

    private static final EstablishmentId SAKURA = new EstablishmentId(UUID.randomUUID());
    private static final Instant NOW = Instant.parse("2026-12-02T12:00:00Z");

    private static DeliveryHours hours(DayOfWeek day, String opens, String closes) {
        return new DeliveryHours(day, LocalTime.parse(opens), LocalTime.parse(closes));
    }

    private static DeliverySettings with(boolean enabled, String address, Set<PaymentMethod> pay,
                                         List<DeliveryHours> week) {
        return DeliverySettings.defaults(SAKURA, NOW).update(enabled, address, 30, pay, false, false, week, NOW);
    }

    /** Uma data de dezembro de 2026 no dia da semana pedido (a semana de 07/12, segunda). */
    private static LocalDateTime at(DayOfWeek day, String time) {
        return LocalDateTime.of(2026, 12, 6 + day.getValue(), 0, 0).with(LocalTime.parse(time));
    }

    @Test
    void aNewRestaurantStartsOffWithThirtyMinutesAndAllPayments() {
        DeliverySettings settings = DeliverySettings.defaults(SAKURA, NOW);

        assertThat(settings.enabled()).isFalse();
        assertThat(settings.prepMinutes()).isEqualTo(30);
        assertThat(settings.payOnPickup()).containsExactlyInAnyOrder(PaymentMethod.values());
        assertThat(settings.acceptsOrdersAt(at(FRIDAY, "20:00"))).isFalse();
    }

    @Test
    void turningOnNeedsTheAddressAndAPaymentMethod() {
        assertThatThrownBy(() -> with(true, "  ", Set.of(PaymentMethod.PIX), List.of()))
                .isInstanceOf(InvalidValueException.class).hasMessageContaining("endereço");
        assertThatThrownBy(() -> with(true, "Rua das Flores, 120", Set.of(), List.of()))
                .isInstanceOf(InvalidValueException.class).hasMessageContaining("forma de pagamento");
        // Desligado, dá para salvar pela metade.
        assertThat(with(false, null, Set.of(), List.of()).pickupAddress()).isNull();
        assertThat(with(true, "  Rua   das Flores, 120 ", Set.of(PaymentMethod.CASH), List.of()).pickupAddress())
                .isEqualTo("Rua das Flores, 120");
    }

    @Test
    void thePrepTimeGoesFromFiveToOneHundredEighty() {
        DeliverySettings base = DeliverySettings.defaults(SAKURA, NOW);
        assertThatThrownBy(() -> base.update(false, null, 4, Set.of(), false, false, List.of(), NOW))
                .isInstanceOf(InvalidValueException.class);
        assertThatThrownBy(() -> base.update(false, null, 181, Set.of(), false, false, List.of(), NOW))
                .isInstanceOf(InvalidValueException.class);
        assertThat(base.update(false, null, 180, Set.of(), false, false, List.of(), NOW).prepMinutes()).isEqualTo(180);
    }

    @Test
    void hoursThatCrossEachOtherAreRefused() {
        assertThatThrownBy(() -> with(false, null, Set.of(), List.of(hours(FRIDAY, "18:00", "23:00"),
                hours(FRIDAY, "22:00", "23:30")))).isInstanceOf(InvalidValueException.class)
                .hasMessageContaining("sexta");
        // Sexta até 01:00 cruza com o sábado que abre à meia-noite e meia.
        assertThatThrownBy(() -> with(false, null, Set.of(), List.of(hours(FRIDAY, "18:00", "01:00"),
                hours(SATURDAY, "00:30", "02:00")))).isInstanceOf(InvalidValueException.class);
        // Domingo até 02:00 cruza com a segunda que abre à 01:00 (a semana dá a volta).
        assertThatThrownBy(() -> with(false, null, Set.of(), List.of(hours(SUNDAY, "20:00", "02:00"),
                hours(MONDAY, "01:00", "03:00")))).isInstanceOf(InvalidValueException.class);
        // Almoço e jantar no mesmo dia, sem se cruzar.
        assertThat(with(false, null, Set.of(), List.of(hours(SUNDAY, "11:30", "15:00"),
                hours(SUNDAY, "18:00", "22:00"))).hours()).hasSize(2);
        assertThatThrownBy(() -> hours(MONDAY, "18:00", "18:00")).isInstanceOf(InvalidValueException.class);
    }

    @Test
    void ordersComeInOnlyWhenOnNotPausedAndInsideTheHours() {
        DeliverySettings open = with(true, "Rua das Flores, 120", Set.of(PaymentMethod.PIX),
                List.of(hours(FRIDAY, "18:00", "00:30"), hours(SUNDAY, "11:30", "15:00")));

        assertThat(open.acceptsOrdersAt(at(FRIDAY, "18:00"))).isTrue();
        assertThat(open.acceptsOrdersAt(at(FRIDAY, "17:59"))).isFalse();
        // Sexta até 00:30 vale até a meia-noite e meia do sábado.
        assertThat(open.acceptsOrdersAt(at(SATURDAY, "00:15"))).isTrue();
        assertThat(open.acceptsOrdersAt(at(SATURDAY, "00:30"))).isFalse();
        assertThat(open.acceptsOrdersAt(at(SUNDAY, "12:00"))).isTrue();
        assertThat(open.acceptsOrdersAt(at(MONDAY, "12:00"))).isFalse();

        assertThat(open.withPaused(true, NOW).acceptsOrdersAt(at(FRIDAY, "20:00"))).isFalse();
        assertThat(open.update(false, "Rua das Flores, 120", 30, Set.of(PaymentMethod.PIX), false, false,
                open.hours(), NOW).acceptsOrdersAt(at(FRIDAY, "20:00"))).isFalse();
    }

    @Test
    void sundayNightGoesIntoMonday() {
        DeliverySettings open = with(true, "Rua das Flores, 120", Set.of(PaymentMethod.PIX),
                List.of(hours(SUNDAY, "22:00", "01:00")));
        assertThat(open.acceptsOrdersAt(at(MONDAY, "00:30"))).isTrue();
        assertThat(open.acceptsOrdersAt(at(SATURDAY, "00:30"))).isFalse();
    }

    @Test
    void outsideTheHoursTheWhatsAppReplySaysWhenItOpens() {
        DeliverySettings open = with(true, "Rua das Flores, 120", Set.of(PaymentMethod.PIX),
                List.of(hours(FRIDAY, "18:00", "00:30"), hours(SUNDAY, "11:30", "15:00")));

        assertThat(open.closedNoteAt(at(FRIDAY, "15:00"))).isEqualTo("Estamos fechados agora: o delivery abre hoje às 18:00.");
        assertThat(open.closedNoteAt(at(SATURDAY, "10:00")))
                .isEqualTo("Estamos fechados agora: o delivery abre amanhã às 11:30.");
        assertThat(open.closedNoteAt(at(MONDAY, "10:00")))
                .isEqualTo("Estamos fechados agora: o delivery abre sexta às 18:00.");
        // Aberto, pausado (sem hora para voltar) ou desligado: nada a dizer.
        assertThat(open.closedNoteAt(at(FRIDAY, "20:00"))).isNull();
        assertThat(open.withPaused(true, NOW).closedNoteAt(at(MONDAY, "10:00"))).isNull();
        assertThat(with(false, null, Set.of(), List.of()).closedNoteAt(at(MONDAY, "10:00"))).isNull();
    }

    @Test
    void theCourierAssemblesOnlyWhenTheRestaurantTurnsItOn() {
        DeliverySettings defaults = DeliverySettings.defaults(SAKURA, NOW);
        assertThat(defaults.courierAssembles()).isFalse();
        DeliverySettings on = defaults.update(false, null, 30, Set.of(), false, false, true, List.of(), NOW);
        assertThat(on.courierAssembles()).isTrue();
        // A pausa e a tela antiga (sem a opção) não mexem nela.
        assertThat(on.withPaused(true, NOW).courierAssembles()).isTrue();
        assertThat(on.update(false, null, 30, Set.of(), false, false, List.of(), NOW).courierAssembles()).isTrue();
    }
}
