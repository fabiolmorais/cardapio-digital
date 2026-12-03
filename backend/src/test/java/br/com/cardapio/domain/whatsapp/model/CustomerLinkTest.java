package br.com.cardapio.domain.whatsapp.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.shared.model.PhoneNumber;
import br.com.cardapio.domain.shared.model.TokenHash;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CustomerLinkTest {

    private static final Instant NOW = Instant.parse("2026-12-03T22:00:00Z");

    private static CustomerLink issue(String profileName) {
        return CustomerLink.issue(new EstablishmentId(UUID.randomUUID()), new PhoneNumber("(11) 98765-4321"),
                profileName, TokenHash.of("token"), NOW);
    }

    @Test
    void theNameComesFromTheWhatsAppProfile() {
        assertThat(issue("  João   Silva ").name()).isEqualTo("João Silva");
        assertThat(issue(null).name()).isEqualTo(CustomerLink.UNNAMED);
        assertThat(issue("x".repeat(60)).name()).hasSize(40);
    }

    @Test
    void itWorksOnceForTwelveHours() {
        CustomerLink link = issue("João");
        assertThat(link.isUsableAt(NOW.plus(Duration.ofHours(11)))).isTrue();
        assertThat(link.isUsableAt(NOW.plus(Duration.ofHours(12)))).isFalse();
        assertThat(link.use(NOW).isUsableAt(NOW)).isFalse();
    }
}
