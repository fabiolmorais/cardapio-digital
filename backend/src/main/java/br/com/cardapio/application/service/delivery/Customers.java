package br.com.cardapio.application.service.delivery;

import br.com.cardapio.application.port.in.delivery.CustomerSessionStarted;
import br.com.cardapio.application.port.in.delivery.CustomerView;
import br.com.cardapio.application.port.out.customer.CustomerPort;
import br.com.cardapio.application.port.out.customer.CustomerSessionPort;
import br.com.cardapio.application.port.out.security.RandomTokenGenerator;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.customer.model.Customer;
import br.com.cardapio.domain.customer.model.CustomerSession;
import br.com.cardapio.domain.shared.model.PhoneNumber;
import br.com.cardapio.domain.shared.model.TokenHash;

import java.time.Instant;
import java.util.Optional;
import java.util.function.Function;

/** O cliente identificado neste celular: a sessão do cookie, válida e deste restaurante. */
final class Customers {

    private Customers() {
    }

    static Optional<Customer> current(CustomerSessionPort sessions, CustomerPort customers,
                                      EstablishmentId establishmentId, String sessionToken, Instant now) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return Optional.empty();
        }
        return sessions.findByToken(establishmentId, TokenHash.of(sessionToken))
                .filter(s -> s.isValidAt(now))
                .map(CustomerSession::customerId)
                .flatMap(id -> customers.findById(establishmentId, id));
    }

    /**
     * O celular confirmado (pelo código, pela mensagem ou pelo link do WhatsApp) ganha a sessão de 90
     * dias. O cliente que já existe continua o mesmo; `rename` troca o nome dele pelo que acabou de
     * informar (o link do WhatsApp traz só o nome do perfil, e não troca).
     */
    static CustomerSessionStarted startSession(CustomerPort customers, CustomerSessionPort sessions,
                                               RandomTokenGenerator tokens, EstablishmentId establishmentId,
                                               PhoneNumber phone, String name, boolean rename, Instant now,
                                               Function<Customer, CustomerView> view) {
        Customer customer = customers.findByPhone(establishmentId, phone)
                .map(c -> c.seen(rename ? name : c.name(), now))
                .orElseGet(() -> Customer.register(establishmentId, phone, name, now));
        customers.save(customer);
        String token = tokens.generate();
        CustomerSession session = CustomerSession.start(customer, TokenHash.of(token), now);
        sessions.insert(session);
        return new CustomerSessionStarted(token, session.expiresAt(), view.apply(customer));
    }
}
