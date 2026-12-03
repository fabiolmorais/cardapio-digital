package br.com.cardapio.domain.whatsapp.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.shared.model.PhoneNumber;
import br.com.cardapio.domain.shared.model.TokenHash;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class WhatsAppConfirmationTest {

    private static final Instant NOW = Instant.parse("2026-12-03T22:00:00Z");

    private static WhatsAppConfirmation started() {
        return WhatsAppConfirmation.start(new EstablishmentId(UUID.randomUUID()), new PhoneNumber("(11) 98765-4321"),
                " João ", "4821", TokenHash.of("segredo-da-tela"), NOW);
    }

    @Test
    void theCodeIsFoundInTheMessageEvenIfTheCustomerChangedTheText() {
        String message = WhatsAppConfirmation.message("Sakura Sushi", "4821");
        assertThat(message).isEqualTo("Confirmar meu pedido no Sakura Sushi · código 4821");
        assertThat(WhatsAppConfirmation.codeIn(message)).contains("4821");
        assertThat(WhatsAppConfirmation.codeIn("CODIGO: 0042 obrigado")).contains("0042");
        assertThat(WhatsAppConfirmation.codeIn("Quero ver o cardápio")).isEmpty();
        assertThat(WhatsAppConfirmation.codeIn(null)).isEmpty();
    }

    @Test
    void itWaitsTenMinutesAndOpensTheSessionOnlyOnce() {
        WhatsAppConfirmation confirmation = started();
        assertThat(confirmation.name()).isEqualTo("João");
        assertThat(confirmation.matches("4821")).isTrue();
        assertThat(confirmation.matches("4822")).isFalse();
        assertThat(confirmation.isOpenAt(NOW.plus(Duration.ofMinutes(9)))).isTrue();
        assertThat(confirmation.isOpenAt(NOW.plus(Duration.ofMinutes(10)))).isFalse();
        assertThat(confirmation.isClaimable()).isFalse();

        WhatsAppConfirmation confirmed = confirmation.confirm(NOW);
        assertThat(confirmed.isOpenAt(NOW)).isFalse();
        assertThat(confirmed.isClaimable()).isTrue();
        assertThat(confirmed.claim(NOW).isClaimable()).isFalse();
    }
}
