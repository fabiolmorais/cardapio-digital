package br.com.cardapio.domain.whatsapp.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.shared.exception.InvalidValueException;
import br.com.cardapio.domain.shared.model.PhoneNumber;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WhatsAppAccountTest {

    private static final EstablishmentId SAKURA = new EstablishmentId(UUID.randomUUID());
    private static final Instant NOW = Instant.parse("2026-12-03T22:00:00Z");
    private static final String LINK = "https://ohchefe.app.br/d/sakura?c=abc";

    @Test
    void aNewRestaurantRepliesWithTheDefaultTextAndHasNoNumber() {
        WhatsAppAccount account = WhatsAppAccount.defaults(SAKURA, NOW);
        assertThat(account.isConnected()).isFalse();
        assertThat(account.autoReply()).isTrue();
        assertThat(account.reply("Sakura Sushi", LINK, null)).isEqualTo("""
                Oi! Este é o cardápio do Sakura Sushi para pedir:
                https://ohchefe.app.br/d/sakura?c=abc

                Se preferir falar com a gente, é só escrever aqui.""");
    }

    @Test
    void theLinkGoesAfterTheFirstParagraphAndTheClosedNoteAfterTheLink() {
        WhatsAppAccount account = WhatsAppAccount.defaults(SAKURA, NOW)
                .withAutoReply(true, "Olá! Peça por aqui:\r\n\n\n\nQualquer dúvida, chama.", NOW);
        assertThat(account.reply("Sakura Sushi", LINK, "O delivery abre hoje às 18:00.")).isEqualTo("""
                Olá! Peça por aqui:
                https://ohchefe.app.br/d/sakura?c=abc

                O delivery abre hoje às 18:00.

                Qualquer dúvida, chama.""");
        // Só um parágrafo: o link vem embaixo dele.
        assertThat(account.withAutoReply(true, "Cardápio:", NOW).reply("Sakura Sushi", LINK, null))
                .isEqualTo("Cardápio:\n" + LINK);
    }

    @Test
    void anEmptyTextGoesBackToTheDefaultAndALongOneIsRefused() {
        WhatsAppAccount account = WhatsAppAccount.defaults(SAKURA, NOW);
        assertThat(account.withAutoReply(false, "   ", NOW).replyText()).isNull();
        assertThatThrownBy(() -> account.withAutoReply(true, "a".repeat(601), NOW))
                .isInstanceOf(InvalidValueException.class);
    }

    @Test
    void connectingKeepsTheReplyAndDisconnectingClearsTheNumber() {
        WhatsAppAccount connected = WhatsAppAccount.defaults(SAKURA, NOW).withAutoReply(false, "Oi:", NOW)
                .connect("123456789", new PhoneNumber("(11) 3456-7890"), NOW);
        assertThat(connected.isConnected()).isTrue();
        assertThat(connected.autoReply()).isFalse();
        assertThat(connected.disconnect(NOW).isConnected()).isFalse();
        assertThat(connected.disconnect(NOW).replyText()).isEqualTo("Oi:");
        assertThatThrownBy(() -> WhatsAppAccount.defaults(SAKURA, NOW)
                .connect("abc", new PhoneNumber("(11) 3456-7890"), NOW)).isInstanceOf(InvalidValueException.class);
    }
}
