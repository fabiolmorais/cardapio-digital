package br.com.cardapio.application.service.whatsapp;

import br.com.cardapio.application.port.in.whatsapp.InboundWhatsAppMessage;
import br.com.cardapio.application.port.in.whatsapp.ReceiveWhatsAppUseCase;
import br.com.cardapio.application.port.out.account.EstablishmentTimeZonePort;
import br.com.cardapio.application.port.out.brand.BrandPort;
import br.com.cardapio.application.port.out.delivery.DeliverySettingsPort;
import br.com.cardapio.application.port.out.delivery.StorefrontPort;
import br.com.cardapio.application.port.out.messaging.MessagingPort;
import br.com.cardapio.application.port.out.security.RandomTokenGenerator;
import br.com.cardapio.application.port.out.whatsapp.CustomerLinkPort;
import br.com.cardapio.application.port.out.whatsapp.WhatsAppAccountPort;
import br.com.cardapio.application.port.out.whatsapp.WhatsAppConfirmationPort;
import br.com.cardapio.application.port.out.whatsapp.WhatsAppConversationPort;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.customer.exception.MessagingUnavailableException;
import br.com.cardapio.domain.delivery.model.DeliverySettings;
import br.com.cardapio.domain.shared.exception.InvalidValueException;
import br.com.cardapio.domain.shared.model.PhoneNumber;
import br.com.cardapio.domain.shared.model.TokenHash;
import br.com.cardapio.domain.whatsapp.model.CustomerLink;
import br.com.cardapio.domain.whatsapp.model.WhatsAppAccount;
import br.com.cardapio.domain.whatsapp.model.WhatsAppConfirmation;
import br.com.cardapio.domain.whatsapp.model.WhatsAppConversation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * As mensagens que chegam ao WhatsApp do restaurante (ADR 0016, seções 3 e 11). Não é um chatbot: o
 * OhChefe não conversa nem tenta entender a mensagem. Ou ela confirma o celular ("Confirmar meu pedido
 * · código 4821"), ou recebe, uma vez, a resposta automática com o link do cardápio, que já identifica
 * o celular. A resposta fica quieta por 12 horas depois de mandada e quando a equipe respondeu pelo app.
 *
 * <p>Toda mensagem abre (ou renova) a janela de 24 horas em que os avisos do pedido saem sem custo.
 */
public class ReceiveWhatsAppService implements ReceiveWhatsAppUseCase {

    private final WhatsAppAccountPort accounts;
    private final WhatsAppConversationPort conversations;
    private final WhatsAppConfirmationPort confirmations;
    private final CustomerLinkPort links;
    private final DeliverySettingsPort settings;
    private final StorefrontPort storefronts;
    private final BrandPort brands;
    private final EstablishmentTimeZonePort timeZones;
    private final MessagingPort messaging;
    private final RandomTokenGenerator tokens;
    private final Clock clock;
    private final String publicUrl;

    public ReceiveWhatsAppService(WhatsAppAccountPort accounts, WhatsAppConversationPort conversations,
                                  WhatsAppConfirmationPort confirmations, CustomerLinkPort links,
                                  DeliverySettingsPort settings, StorefrontPort storefronts, BrandPort brands,
                                  EstablishmentTimeZonePort timeZones, MessagingPort messaging,
                                  RandomTokenGenerator tokens, Clock clock, String publicUrl) {
        this.accounts = accounts;
        this.conversations = conversations;
        this.confirmations = confirmations;
        this.links = links;
        this.settings = settings;
        this.storefronts = storefronts;
        this.brands = brands;
        this.timeZones = timeZones;
        this.messaging = messaging;
        this.tokens = tokens;
        this.clock = clock;
        this.publicUrl = publicUrl;
    }

    @Override
    @Transactional
    public void received(InboundWhatsAppMessage message) {
        Optional<WhatsAppAccount> found = accounts.findByPhoneNumberId(message.phoneNumberId());
        Optional<PhoneNumber> from = brazilian(message.from());
        if (found.isEmpty() || from.isEmpty()) {
            return;
        }
        WhatsAppAccount account = found.get();
        EstablishmentId establishmentId = account.establishmentId();
        PhoneNumber phone = from.get();
        Instant now = clock.instant();
        WhatsAppConversation conversation = conversationOf(establishmentId, phone)
                .received(message.sentAt() == null || message.sentAt().isAfter(now) ? now : message.sentAt());

        if (!confirmed(establishmentId, phone, message.text(), now)
                && account.autoReply() && conversation.shouldAutoReplyAt(now)
                && autoReply(account, phone, message.profileName(), now)) {
            conversation = conversation.autoReplied(now);
        }
        conversations.save(conversation);
    }

    @Override
    @Transactional
    public void staffReplied(String phoneNumberId, String to, Instant sentAt) {
        Optional<WhatsAppAccount> found = accounts.findByPhoneNumberId(phoneNumberId);
        Optional<PhoneNumber> phone = brazilian(to);
        if (found.isEmpty() || phone.isEmpty()) {
            return;
        }
        Instant now = clock.instant();
        conversations.save(conversationOf(found.get().establishmentId(), phone.get())
                .staffReplied(sentAt == null || sentAt.isAfter(now) ? now : sentAt));
    }

    /** A mensagem é a do "Confirmar pelo WhatsApp", com o código de uma confirmação esperando. */
    private boolean confirmed(EstablishmentId establishmentId, PhoneNumber phone, String text, Instant now) {
        Optional<String> code = WhatsAppConfirmation.codeIn(text);
        if (code.isEmpty()) {
            return false;
        }
        return confirmations.findOpen(establishmentId, phone, now).stream()
                .filter(c -> c.matches(code.get()))
                .findFirst()
                .map(c -> confirmations.markConfirmed(c.confirm(now)))
                .orElse(false);
    }

    /**
     * Manda o link do cardápio, que já identifica este celular (12 horas, uso único). Só com o delivery
     * ligado: desligado, o link não abre. Fora do horário, diz quando abre. false: não saiu.
     */
    private boolean autoReply(WhatsAppAccount account, PhoneNumber phone, String profileName, Instant now) {
        EstablishmentId establishmentId = account.establishmentId();
        Optional<DeliverySettings> rules = settings.find(establishmentId).filter(DeliverySettings::enabled);
        if (rules.isEmpty()) {
            return false;
        }
        String token = tokens.generate();
        links.insert(CustomerLink.issue(establishmentId, phone, profileName, TokenHash.of(token), now));
        String link = publicUrl + "/d/" + storefronts.slugOf(establishmentId).value() + "?c=" + token;
        String closed = rules.get().closedNoteAt(LocalDateTime.ofInstant(now, timeZones.timeZoneOf(establishmentId)));
        try {
            messaging.send(establishmentId, account.phoneNumberId(), phone,
                    account.reply(brands.find(establishmentId).name(), link, closed));
            return true;
        } catch (MessagingUnavailableException e) {
            // A Meta recusou ou não respondeu: na próxima mensagem do cliente, tenta de novo.
            return false;
        }
    }

    private WhatsAppConversation conversationOf(EstablishmentId establishmentId, PhoneNumber phone) {
        return conversations.find(establishmentId, phone)
                .orElseGet(() -> WhatsAppConversation.start(establishmentId, phone));
    }

    /** Só números do Brasil: os de fora não são clientes do delivery (e não cabem no PhoneNumber). */
    private static Optional<PhoneNumber> brazilian(String waId) {
        if (waId == null || !waId.startsWith("55")) {
            return Optional.empty();
        }
        try {
            return Optional.of(PhoneNumber.fromWhatsApp(waId));
        } catch (InvalidValueException e) {
            return Optional.empty();
        }
    }
}
