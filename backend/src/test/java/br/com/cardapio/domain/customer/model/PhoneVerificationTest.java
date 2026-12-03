package br.com.cardapio.domain.customer.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.shared.model.PhoneNumber;
import br.com.cardapio.domain.shared.model.TokenHash;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class PhoneVerificationTest {

    private static final Instant NOW = Instant.parse("2026-12-03T22:00:00Z");

    private PhoneVerification code(String digits) {
        return PhoneVerification.start(EstablishmentId.newId(), new PhoneNumber("11987654321"), "João",
                TokenHash.of(digits), NOW);
    }

    @Test
    void theRightCodeConfirmsAndCannotBeUsedAgain() {
        PhoneVerification confirmed = code("391827").check("391827", NOW.plusSeconds(60));
        assertThat(confirmed.isConfirmed()).isTrue();
        assertThat(confirmed.isOpenAt(NOW.plusSeconds(61))).isFalse();
        assertThat(confirmed.check("391827", NOW.plusSeconds(62))).isSameAs(confirmed);
    }

    @Test
    void aWrongCodeCountsAnAttemptAndFiveWrongOnesCloseIt() {
        PhoneVerification v = code("391827");
        for (int i = 0; i < PhoneVerification.MAX_ATTEMPTS; i++) {
            v = v.check("000000", NOW.plusSeconds(10));
            assertThat(v.isConfirmed()).isFalse();
        }
        assertThat(v.attempts()).isEqualTo(5);
        assertThat(v.isOpenAt(NOW.plusSeconds(20))).isFalse();
        // Fechado, nem o código certo vale mais.
        assertThat(v.check("391827", NOW.plusSeconds(30)).isConfirmed()).isFalse();
    }

    @Test
    void theCodeExpiresAfterTenMinutes() {
        PhoneVerification v = code("391827");
        assertThat(v.isOpenAt(NOW.plus(PhoneVerification.LIFETIME).minusSeconds(1))).isTrue();
        assertThat(v.check("391827", NOW.plus(PhoneVerification.LIFETIME)).isConfirmed()).isFalse();
    }
}
