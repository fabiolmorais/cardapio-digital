package br.com.cardapio.application.service.delivery;

import br.com.cardapio.application.port.out.customer.CustomerPort;
import br.com.cardapio.application.port.out.customer.CustomerSessionPort;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.customer.model.Customer;
import br.com.cardapio.domain.customer.model.CustomerSession;
import br.com.cardapio.domain.shared.model.TokenHash;

import java.time.Instant;
import java.util.Optional;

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
}
