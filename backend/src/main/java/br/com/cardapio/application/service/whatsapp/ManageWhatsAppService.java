package br.com.cardapio.application.service.whatsapp;

import br.com.cardapio.application.port.in.whatsapp.ManageWhatsAppUseCase;
import br.com.cardapio.application.port.in.whatsapp.WhatsAppView;
import br.com.cardapio.application.port.out.brand.BrandPort;
import br.com.cardapio.application.port.out.delivery.StorefrontPort;
import br.com.cardapio.application.port.out.whatsapp.WhatsAppAccountPort;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.shared.model.PhoneNumber;
import br.com.cardapio.domain.whatsapp.exception.WhatsAppNumberTakenException;
import br.com.cardapio.domain.whatsapp.model.WhatsAppAccount;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/** O WhatsApp do restaurante na gestão (ADR 0016, seção 11; desenho "Gestão · Delivery e WhatsApp"). */
public class ManageWhatsAppService implements ManageWhatsAppUseCase {

    /** A mensagem pronta dos links para divulgar (bio do Instagram, Google, adesivo da embalagem). */
    static final String SHARE_MESSAGE = "Quero ver o cardápio";

    private final WhatsAppAccountPort accounts;
    private final BrandPort brands;
    private final StorefrontPort storefronts;
    private final Clock clock;
    private final String publicUrl;

    public ManageWhatsAppService(WhatsAppAccountPort accounts, BrandPort brands, StorefrontPort storefronts,
                                 Clock clock, String publicUrl) {
        this.accounts = accounts;
        this.brands = brands;
        this.storefronts = storefronts;
        this.clock = clock;
        this.publicUrl = publicUrl;
    }

    @Override
    @Transactional(readOnly = true)
    public WhatsAppView get(EstablishmentId establishmentId) {
        return view(accountOf(establishmentId));
    }

    @Override
    @Transactional
    public WhatsAppView updateAutoReply(EstablishmentId establishmentId, boolean autoReply, String replyText) {
        WhatsAppAccount current = accountOf(establishmentId);
        String name = brands.find(establishmentId).name();
        // O texto igual ao padrão fica como padrão: segue o nome do restaurante se ele mudar.
        String text = replyText != null && replyText.strip().equals(WhatsAppAccount.defaultReply(name)) ? null
                : replyText;
        WhatsAppAccount updated = current.withAutoReply(autoReply, text, clock.instant());
        accounts.save(updated);
        return view(updated);
    }

    @Override
    @Transactional
    public WhatsAppView connect(EstablishmentId establishmentId, String phoneNumberId, String displayPhone) {
        accounts.findByPhoneNumberId(phoneNumberId == null ? "" : phoneNumberId.strip())
                .filter(other -> !other.establishmentId().equals(establishmentId))
                .ifPresent(other -> {
                    throw new WhatsAppNumberTakenException();
                });
        WhatsAppAccount connected = accountOf(establishmentId).connect(phoneNumberId, new PhoneNumber(displayPhone),
                clock.instant());
        accounts.save(connected);
        return view(connected);
    }

    @Override
    @Transactional
    public WhatsAppView disconnect(EstablishmentId establishmentId) {
        WhatsAppAccount disconnected = accountOf(establishmentId).disconnect(clock.instant());
        accounts.save(disconnected);
        return view(disconnected);
    }

    private WhatsAppAccount accountOf(EstablishmentId establishmentId) {
        return accounts.find(establishmentId)
                .orElseGet(() -> WhatsAppAccount.defaults(establishmentId, clock.instant()));
    }

    private WhatsAppView view(WhatsAppAccount account) {
        String name = brands.find(account.establishmentId()).name();
        return new WhatsAppView(account.isConnected(),
                account.isConnected() ? account.displayPhone().value() : null, account.connectedAt(),
                account.autoReply(), account.replyTextOr(name), account.replyText() != null,
                account.isConnected() ? WhatsAppLinks.chat(account.displayPhone(), SHARE_MESSAGE) : null,
                publicUrl + "/d/" + storefronts.slugOf(account.establishmentId()).value());
    }
}
