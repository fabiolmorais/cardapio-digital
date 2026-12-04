package br.com.cardapio.application.port.in.delivery;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.account.model.UserId;
import br.com.cardapio.domain.delivery.model.DeliveryOrderId;

/**
 * O painel Delivery: ver os pedidos, aceitar, recusar, entregar a retirada, mandar a entrega com o
 * motoboy e pausar os pedidos novos.
 */
public interface ManageDeliveryOrdersUseCase {

    DeliveryBoard board(EstablishmentId establishmentId);

    /** Aceita com o tempo de preparo combinado: o pedido vai para a cozinha. */
    void accept(EstablishmentId establishmentId, DeliveryOrderId id, int prepMinutes, UserId by);

    /** Recusa com o motivo que o cliente lê: o pedido não vai para a cozinha nem para a conta. */
    void refuse(EstablishmentId establishmentId, DeliveryOrderId id, String reason, UserId by);

    /** "Recebi e entreguei ao cliente": a retirada termina e a comanda fecha com o pagamento escolhido. */
    void pickUp(EstablishmentId establishmentId, DeliveryOrderId id, UserId by);

    /** "Saiu para entrega": o pedido pronto sai com o motoboy, e o cliente é avisado. */
    void dispatch(EstablishmentId establishmentId, DeliveryOrderId id, UserId by);

    /**
     * "Entregue": o motoboy entregou e recebeu; a comanda fecha com o pagamento escolhido e a taxa de
     * entrega.
     */
    void deliver(EstablishmentId establishmentId, DeliveryOrderId id, UserId by);

    /** "Pausar novos pedidos": o link continua aberto para ver, mas não aceita pedido até retomar. */
    void pause(EstablishmentId establishmentId, boolean paused);
}
