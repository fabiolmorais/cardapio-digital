package br.com.cardapio.application.service.delivery;

import br.com.cardapio.application.port.in.delivery.ConfirmPhoneByWhatsAppUseCase;
import br.com.cardapio.application.port.in.delivery.CustomerSessionStarted;
import br.com.cardapio.application.port.in.delivery.CustomerView;
import br.com.cardapio.application.port.in.delivery.WhatsAppConfirmationStarted;
import br.com.cardapio.application.port.out.brand.BrandPort;
import br.com.cardapio.application.port.out.customer.CustomerPort;
import br.com.cardapio.application.port.out.customer.CustomerSessionPort;
import br.com.cardapio.application.port.out.delivery.DeliveryOrderPort;
import br.com.cardapio.application.port.out.delivery.DeliverySettingsPort;
import br.com.cardapio.application.port.out.delivery.StorefrontPort;
import br.com.cardapio.application.port.out.security.RandomCodeGenerator;
import br.com.cardapio.application.port.out.security.RandomTokenGenerator;
import br.com.cardapio.application.port.out.whatsapp.WhatsAppAccountPort;
import br.com.cardapio.application.port.out.whatsapp.WhatsAppConfirmationPort;
import br.com.cardapio.application.service.whatsapp.WhatsAppLinks;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.customer.exception.TooManyCodesException;
import br.com.cardapio.domain.customer.model.Customer;
import br.com.cardapio.domain.shared.model.PhoneNumber;
import br.com.cardapio.domain.shared.model.TokenHash;
import br.com.cardapio.domain.whatsapp.exception.WhatsAppConfirmationExpiredException;
import br.com.cardapio.domain.whatsapp.exception.WhatsAppNotConnectedException;
import br.com.cardapio.domain.whatsapp.model.WhatsAppAccount;
import br.com.cardapio.domain.whatsapp.model.WhatsAppConfirmation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * "Confirmar pelo WhatsApp" (ADR 0016, seção 3; desenho "Delivery · Confirmar o telefone"): sem custo
 * de mensagem e sem digitar código. A mensagem chega pelo aviso da Meta (ReceiveWhatsAppService), e a
 * tela que pediu, perguntando com o seu segredo, abre a sessão do celular.
 */
public class ConfirmPhoneByWhatsAppService implements ConfirmPhoneByWhatsAppUseCase {

    private final StorefrontPort storefronts;
    private final DeliverySettingsPort settings;
    private final BrandPort brands;
    private final WhatsAppAccountPort accounts;
    private final WhatsAppConfirmationPort confirmations;
    private final CustomerPort customers;
    private final CustomerSessionPort sessions;
    private final DeliveryOrderPort deliveryOrders;
    private final RandomCodeGenerator codes;
    private final RandomTokenGenerator tokens;
    private final Clock clock;

    public ConfirmPhoneByWhatsAppService(StorefrontPort storefronts, DeliverySettingsPort settings, BrandPort brands,
                                         WhatsAppAccountPort accounts, WhatsAppConfirmationPort confirmations,
                                         CustomerPort customers, CustomerSessionPort sessions,
                                         DeliveryOrderPort deliveryOrders, RandomCodeGenerator codes,
                                         RandomTokenGenerator tokens, Clock clock) {
        this.storefronts = storefronts;
        this.settings = settings;
        this.brands = brands;
        this.accounts = accounts;
        this.confirmations = confirmations;
        this.customers = customers;
        this.sessions = sessions;
        this.deliveryOrders = deliveryOrders;
        this.codes = codes;
        this.tokens = tokens;
        this.clock = clock;
    }

    @Override
    @Transactional
    public WhatsAppConfirmationStarted start(String slug, String phone, String name) {
        Instant now = clock.instant();
        EstablishmentId establishmentId = Storefronts.resolve(storefronts, settings, slug).establishmentId();
        WhatsAppAccount account = accounts.find(establishmentId).filter(WhatsAppAccount::isConnected)
                .orElseThrow(WhatsAppNotConnectedException::new);
        PhoneNumber number = new PhoneNumber(phone);
        String cleanName = Customer.normalizeName(name);
        if (confirmations.countSince(establishmentId, number, now.minus(WhatsAppConfirmation.WINDOW))
                >= WhatsAppConfirmation.MAX_PER_WINDOW) {
            throw new TooManyCodesException();
        }
        String code = codes.digits(WhatsAppConfirmation.CODE_LENGTH);
        String pollToken = tokens.generate();
        WhatsAppConfirmation confirmation = WhatsAppConfirmation.start(establishmentId, number, cleanName, code,
                TokenHash.of(pollToken), now);
        confirmations.insert(confirmation);
        String message = WhatsAppConfirmation.message(brands.find(establishmentId).name(), code);
        return new WhatsAppConfirmationStarted(pollToken, message, WhatsAppLinks.chat(account.displayPhone(), message),
                confirmation.expiresAt());
    }

    @Override
    @Transactional
    public Optional<CustomerSessionStarted> poll(String slug, String pollToken) {
        Instant now = clock.instant();
        EstablishmentId establishmentId = Storefronts.resolve(storefronts, settings, slug).establishmentId();
        if (pollToken == null || pollToken.isBlank()) {
            throw new WhatsAppConfirmationExpiredException();
        }
        WhatsAppConfirmation confirmation = confirmations.findByPollToken(establishmentId, TokenHash.of(pollToken))
                .orElseThrow(WhatsAppConfirmationExpiredException::new);
        if (confirmation.isClaimable()) {
            if (!confirmations.markClaimed(confirmation.claim(now))) {
                throw new WhatsAppConfirmationExpiredException();
            }
            return Optional.of(Customers.startSession(customers, sessions, tokens, establishmentId,
                    confirmation.phone(), confirmation.name(), true, now, this::view));
        }
        if (!confirmation.isOpenAt(now)) {
            throw new WhatsAppConfirmationExpiredException();
        }
        return Optional.empty();
    }

    private CustomerView view(Customer customer) {
        return new CustomerView(customer.name(), customer.maskedPhone(),
                deliveryOrders.hasFinishedOrder(customer.establishmentId(), customer.id()));
    }
}
