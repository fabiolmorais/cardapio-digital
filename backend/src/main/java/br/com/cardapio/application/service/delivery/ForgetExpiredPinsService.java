package br.com.cardapio.application.service.delivery;

import br.com.cardapio.application.port.in.delivery.ForgetExpiredPinsUseCase;
import br.com.cardapio.application.port.out.customer.CustomerAddressPort;
import br.com.cardapio.application.port.out.delivery.DeliveryOrderPort;
import br.com.cardapio.domain.customer.model.CustomerAddress;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

public class ForgetExpiredPinsService implements ForgetExpiredPinsUseCase {

    private final CustomerAddressPort addresses;
    private final DeliveryOrderPort deliveryOrders;
    private final Clock clock;

    public ForgetExpiredPinsService(CustomerAddressPort addresses, DeliveryOrderPort deliveryOrders, Clock clock) {
        this.addresses = addresses;
        this.deliveryOrders = deliveryOrders;
        this.clock = clock;
    }

    @Override
    @Transactional
    public int forgetExpired() {
        Instant cutoff = clock.instant().minus(CustomerAddress.PIN_VALIDITY);
        // Os pinos dos endereços salvos e a cópia do ponto nos pedidos de entrega.
        return addresses.forgetPinsConfirmedBefore(cutoff) + deliveryOrders.forgetPointsPlacedBefore(cutoff);
    }
}
