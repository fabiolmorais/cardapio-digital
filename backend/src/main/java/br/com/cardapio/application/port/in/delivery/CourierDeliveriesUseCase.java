package br.com.cardapio.application.port.in.delivery;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.account.model.UserId;
import br.com.cardapio.domain.delivery.model.DeliveryOrderId;
import br.com.cardapio.domain.delivery.model.DeliveryTripId;

import java.util.List;

/**
 * O app do entregador (RF47, etapa D3.3): a viagem dele, a entrega de cada parada e, se o restaurante
 * deixa, a viagem que ele mesmo monta com os pedidos prontos. Quem chama é sempre o entregador logado:
 * ele só vê e só marca as próprias entregas.
 */
public interface CourierDeliveriesUseCase {

    CourierDeliveries deliveries(EstablishmentId establishmentId, UserId courier);

    /** O entregador sai com os pedidos que escolheu, na ordem; só com a opção do restaurante ligada. */
    DeliveryTripId assemble(EstablishmentId establishmentId, UserId courier, List<DeliveryOrderId> stops);

    /** "Entregue": só uma parada da viagem dele na rua (as outras não existem para ele: 404). */
    void deliver(EstablishmentId establishmentId, UserId courier, DeliveryOrderId stop);
}
