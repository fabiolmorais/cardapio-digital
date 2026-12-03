package br.com.cardapio.domain.whatsapp.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.shared.model.PhoneNumber;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class WhatsAppConversationTest {

    private static final Instant NOW = Instant.parse("2026-12-03T22:00:00Z");
    private static final WhatsAppConversation NEW = WhatsAppConversation.start(
            new EstablishmentId(UUID.randomUUID()), new PhoneNumber("(11) 98765-4321"));

    @Test
    void theCustomersMessageOpensTheWindowFor24Hours() {
        assertThat(NEW.isWindowOpenAt(NOW)).isFalse();
        WhatsAppConversation wrote = NEW.received(NOW);
        assertThat(wrote.isWindowOpenAt(NOW.plus(Duration.ofHours(23)))).isTrue();
        assertThat(wrote.isWindowOpenAt(NOW.plus(Duration.ofHours(24)))).isFalse();
        // Uma mensagem mais antiga chegando atrasada não encurta a janela.
        assertThat(wrote.received(NOW.minus(Duration.ofHours(1))).lastInboundAt()).isEqualTo(NOW);
    }

    @Test
    void theAutoReplyGoesOnceEvery12HoursAndStaysQuietAfterTheStaffReplies() {
        assertThat(NEW.shouldAutoReplyAt(NOW)).isTrue();
        WhatsAppConversation replied = NEW.autoReplied(NOW);
        assertThat(replied.shouldAutoReplyAt(NOW.plus(Duration.ofHours(11)))).isFalse();
        assertThat(replied.shouldAutoReplyAt(NOW.plus(Duration.ofHours(12)))).isTrue();

        WhatsAppConversation staff = NEW.staffReplied(NOW);
        assertThat(staff.shouldAutoReplyAt(NOW.plus(Duration.ofHours(1)))).isFalse();
        assertThat(staff.shouldAutoReplyAt(NOW.plus(Duration.ofHours(12)))).isTrue();
    }
}
