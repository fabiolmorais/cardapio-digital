package br.com.cardapio.application.service.delivery;

import br.com.cardapio.application.port.in.delivery.ForgetExpiredPinsUseCase;
import br.com.cardapio.application.port.out.customer.CustomerAddressPort;
import br.com.cardapio.domain.customer.model.CustomerAddress;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

public class ForgetExpiredPinsService implements ForgetExpiredPinsUseCase {

    private final CustomerAddressPort addresses;
    private final Clock clock;

    public ForgetExpiredPinsService(CustomerAddressPort addresses, Clock clock) {
        this.addresses = addresses;
        this.clock = clock;
    }

    @Override
    @Transactional
    public int forgetExpired() {
        return addresses.forgetPinsConfirmedBefore(clock.instant().minus(CustomerAddress.PIN_VALIDITY));
    }
}
