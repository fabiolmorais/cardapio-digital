package br.com.cardapio.domain.customer.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.shared.exception.InvalidValueException;
import br.com.cardapio.domain.shared.model.PhoneNumber;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CustomerTest {

    private static final Instant NOW = Instant.parse("2026-12-03T22:00:00Z");
    private final EstablishmentId sakura = EstablishmentId.newId();

    @Test
    void theNameIsTidiedAndRequired() {
        Customer joao = Customer.register(sakura, new PhoneNumber("(11) 98765-4321"), "  João   Silva ", NOW);
        assertThat(joao.name()).isEqualTo("João Silva");
        assertThatThrownBy(() -> Customer.register(sakura, new PhoneNumber("11987654321"), " ", NOW))
                .isInstanceOf(InvalidValueException.class);
        assertThatThrownBy(() -> Customer.register(sakura, new PhoneNumber("11987654321"), "J".repeat(41), NOW))
                .isInstanceOf(InvalidValueException.class);
    }

    @Test
    void thePhoneOnScreenShowsOnlyTheLastFourDigits() {
        assertThat(Customer.register(sakura, new PhoneNumber("11987654321"), "João", NOW).maskedPhone())
                .isEqualTo("(11) •••••-4321");
        assertThat(Customer.register(sakura, new PhoneNumber("1133334444"), "Ana", NOW).maskedPhone())
                .isEqualTo("(11) ••••-4444");
    }

    @Test
    void comingBackKeepsTheCustomerAndTakesTheNewName() {
        Customer joao = Customer.register(sakura, new PhoneNumber("11987654321"), "João", NOW);
        Customer again = joao.seen("João Pedro", NOW.plusSeconds(3600));
        assertThat(again.id()).isEqualTo(joao.id());
        assertThat(again.name()).isEqualTo("João Pedro");
        assertThat(again.createdAt()).isEqualTo(NOW);
        assertThat(again.lastSeenAt()).isEqualTo(NOW.plusSeconds(3600));
    }

    @Test
    void theSessionLastsNinetyDays() {
        Customer joao = Customer.register(sakura, new PhoneNumber("11987654321"), "João", NOW);
        CustomerSession session = CustomerSession.start(joao, br.com.cardapio.domain.shared.model.TokenHash.of("t"), NOW);
        assertThat(session.isValidAt(NOW.plus(CustomerSession.LIFETIME).minusSeconds(1))).isTrue();
        assertThat(session.isValidAt(NOW.plus(CustomerSession.LIFETIME))).isFalse();
    }
}
