package br.com.cardapio.application.port.in.delivery;

import br.com.cardapio.domain.delivery.model.DeliveryTripId;

/**
 * A viagem do entregador (RF47, etapa D3.2): a equipe marca os pedidos prontos, escolhe quem leva e a
 * ordem das paradas, e todos saem de uma vez. Cada cliente recebe o aviso de saída, como no "Saiu para
 * entrega" de um pedido só. A viagem termina quando a última parada é entregue.
 */
public interface DispatchDeliveryTripUseCase {

    DeliveryTripId dispatch(DispatchDeliveryTripCommand command);
}
