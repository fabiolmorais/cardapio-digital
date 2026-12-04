package br.com.cardapio.application.port.out.delivery;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.customer.model.CustomerId;
import br.com.cardapio.domain.delivery.model.DeliveryOrder;
import br.com.cardapio.domain.delivery.model.DeliveryOrderId;
import br.com.cardapio.domain.delivery.model.DeliveryStatus;
import br.com.cardapio.domain.order.model.OrderId;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Os pedidos de delivery e de retirada. */
public interface DeliveryOrderPort {

    /**
     * O teto do painel: os pedidos andando são poucos (eles terminam em minutos), e o painel mostra todos
     * de uma vez, como um quadro, e não como uma lista paginada. O teto só protege a resposta.
     */
    int MAX_ACTIVE = 200;

    void insert(DeliveryOrder order);

    /**
     * O pedido da página pública. O token é aleatório e único no sistema: ele sozinho diz o
     * restaurante, como o token da mesa.
     */
    Optional<DeliveryOrder> findByToken(String publicToken);

    /** O cliente já recebeu (ou retirou) um pedido neste restaurante: a trava contra trote. */
    boolean hasFinishedOrder(EstablishmentId establishmentId, CustomerId customerId);

    /** Quantos pedidos o cliente enviou depois do instante (o limite contra trote). */
    long countPlacedSince(EstablishmentId establishmentId, CustomerId customerId, Instant since);

    Optional<DeliveryOrder> findById(EstablishmentId establishmentId, DeliveryOrderId id);

    /** O pedido de delivery de um pedido da comanda (a cozinha só conhece o pedido). */
    Optional<DeliveryOrder> findByOrder(EstablishmentId establishmentId, OrderId orderId);

    /**
     * Grava o passo novo só se o pedido ainda estiver no status de antes: duas pessoas respondendo
     * juntas, vale a primeira. Verdadeiro se gravou.
     */
    boolean update(DeliveryOrder changed, DeliveryStatus expectedStatus);

    /**
     * O painel Delivery: os pedidos ainda andando (recebidos, em preparo e prontos), com o número, o
     * cliente e quantos pedidos ele já buscou aqui, do mais antigo ao mais novo; até {@link #MAX_ACTIVE}.
     */
    List<DeliveryBoardEntry> findActive(EstablishmentId establishmentId);

    /** Quantos pedidos chegaram depois do instante (o "5 pedidos hoje" do painel). */
    long countPlacedSince(EstablishmentId establishmentId, Instant since);

    /**
     * Os pontos dos pedidos de entrega enviados antes do corte saem (os 30 dias dos termos do Google); o
     * endereço escrito fica. Vale para todos os restaurantes: é a tarefa agendada de retenção.
     */
    int forgetPointsPlacedBefore(Instant cutoff);
}
