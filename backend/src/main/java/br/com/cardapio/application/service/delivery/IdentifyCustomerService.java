package br.com.cardapio.application.service.delivery;

import br.com.cardapio.application.port.in.delivery.ConfirmPhoneCodeCommand;
import br.com.cardapio.application.port.in.delivery.CustomerSessionStarted;
import br.com.cardapio.application.port.in.delivery.CustomerView;
import br.com.cardapio.application.port.in.delivery.IdentifyCustomerUseCase;
import br.com.cardapio.application.port.in.delivery.RequestPhoneCodeCommand;
import br.com.cardapio.application.port.out.brand.BrandPort;
import br.com.cardapio.application.port.out.customer.CustomerPort;
import br.com.cardapio.application.port.out.customer.CustomerSessionPort;
import br.com.cardapio.application.port.out.customer.PhoneVerificationPort;
import br.com.cardapio.application.port.out.delivery.DeliveryOrderPort;
import br.com.cardapio.application.port.out.delivery.DeliverySettingsPort;
import br.com.cardapio.application.port.out.delivery.StorefrontPort;
import br.com.cardapio.application.port.out.messaging.MessagingPort;
import br.com.cardapio.application.port.out.security.RandomCodeGenerator;
import br.com.cardapio.application.port.out.security.RandomTokenGenerator;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.customer.exception.TooManyCodesException;
import br.com.cardapio.domain.customer.exception.VerificationCodeInvalidException;
import br.com.cardapio.domain.customer.model.Customer;
import br.com.cardapio.domain.customer.model.CustomerSession;
import br.com.cardapio.domain.customer.model.PhoneVerification;
import br.com.cardapio.domain.shared.model.PhoneNumber;
import br.com.cardapio.domain.shared.model.TokenHash;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * O cliente do delivery se identifica pelo celular (ADR 0016, seção 3), pelo código de 6 números
 * (desenho "Delivery · Confirmar o telefone"). Confirmado, o celular fica identificado por 90 dias.
 * O caminho principal, pelo WhatsApp do restaurante (o cliente escreve primeiro, sem código), chega na D1.4.
 */
public class IdentifyCustomerService implements IdentifyCustomerUseCase {

    private final StorefrontPort storefronts;
    private final DeliverySettingsPort settings;
    private final BrandPort brands;
    private final PhoneVerificationPort verifications;
    private final CustomerPort customers;
    private final CustomerSessionPort sessions;
    private final DeliveryOrderPort deliveryOrders;
    private final MessagingPort messaging;
    private final RandomCodeGenerator codes;
    private final RandomTokenGenerator tokens;
    private final Clock clock;

    public IdentifyCustomerService(StorefrontPort storefronts, DeliverySettingsPort settings, BrandPort brands,
                                   PhoneVerificationPort verifications, CustomerPort customers,
                                   CustomerSessionPort sessions, DeliveryOrderPort deliveryOrders,
                                   MessagingPort messaging, RandomCodeGenerator codes, RandomTokenGenerator tokens,
                                   Clock clock) {
        this.storefronts = storefronts;
        this.settings = settings;
        this.brands = brands;
        this.verifications = verifications;
        this.customers = customers;
        this.sessions = sessions;
        this.deliveryOrders = deliveryOrders;
        this.messaging = messaging;
        this.codes = codes;
        this.tokens = tokens;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void requestCode(RequestPhoneCodeCommand command) {
        Instant now = clock.instant();
        EstablishmentId establishmentId = Storefronts.resolve(storefronts, settings, command.slug()).establishmentId();
        PhoneNumber phone = new PhoneNumber(command.phone());
        String name = Customer.normalizeName(command.name());
        // Cada código é uma mensagem paga: poucos por celular (o limite por IP fica no filtro da API).
        if (verifications.countSince(establishmentId, phone, now.minus(PhoneVerification.WINDOW))
                >= PhoneVerification.MAX_PER_WINDOW) {
            throw new TooManyCodesException();
        }
        String code = codes.digits(PhoneVerification.CODE_LENGTH);
        verifications.insert(PhoneVerification.start(establishmentId, phone, name, TokenHash.of(code), now));
        // Sem envio configurado, a mensagem não sai e nada fica gravado (a transação volta).
        messaging.send(establishmentId, phone, brands.find(establishmentId).name() + ": o seu código para pedir é "
                + code + ". Vale por 10 minutos. Não passe este código para ninguém.");
    }

    /** A tentativa errada fica gravada (conta para o limite), mesmo com a resposta de erro. */
    @Override
    @Transactional(noRollbackFor = VerificationCodeInvalidException.class)
    public CustomerSessionStarted confirmCode(ConfirmPhoneCodeCommand command) {
        Instant now = clock.instant();
        EstablishmentId establishmentId = Storefronts.resolve(storefronts, settings, command.slug()).establishmentId();
        PhoneNumber phone = new PhoneNumber(command.phone());
        PhoneVerification verification = verifications.findLatest(establishmentId, phone)
                .filter(v -> v.isOpenAt(now))
                .orElseThrow(VerificationCodeInvalidException::new);
        PhoneVerification checked = verification.check(command.code(), now);
        if (!verifications.saveIfUnconfirmed(checked) || !checked.isConfirmed()) {
            throw new VerificationCodeInvalidException();
        }

        Customer customer = customers.findByPhone(establishmentId, phone)
                .map(c -> c.seen(checked.name(), now))
                .orElseGet(() -> Customer.register(establishmentId, phone, checked.name(), now));
        customers.save(customer);
        String token = tokens.generate();
        CustomerSession session = CustomerSession.start(customer, TokenHash.of(token), now);
        sessions.insert(session);
        return new CustomerSessionStarted(token, session.expiresAt(), view(customer));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CustomerView> current(String slug, String sessionToken) {
        EstablishmentId establishmentId = Storefronts.resolve(storefronts, settings, slug).establishmentId();
        return Customers.current(sessions, customers, establishmentId, sessionToken, clock.instant()).map(this::view);
    }

    @Override
    @Transactional
    public void forget(String slug, String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return;
        }
        EstablishmentId establishmentId = Storefronts.resolve(storefronts, settings, slug).establishmentId();
        sessions.delete(establishmentId, TokenHash.of(sessionToken));
    }

    private CustomerView view(Customer customer) {
        return new CustomerView(customer.name(), customer.maskedPhone(),
                deliveryOrders.hasFinishedOrder(customer.establishmentId(), customer.id()));
    }
}
