package br.com.cardapio.application.port.out.delivery;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.delivery.model.DeliveryOrderId;
import br.com.cardapio.domain.delivery.model.DeliveryTrip;

import java.util.List;
import java.util.Optional;

/** As viagens dos entregadores. Toda operação recebe o restaurante. */
public interface DeliveryTripPort {

    /**
     * Grava a viagem nova com as paradas, só se o entregador não estiver em outra viagem na rua: dois
     * aparelhos montando juntas, vale a primeira. Verdadeiro se gravou.
     */
    boolean insert(DeliveryTrip trip);

    /**
     * A viagem na rua que leva o pedido, travada até o fim da transação: duas paradas entregues ao mesmo
     * tempo, a segunda espera e vê a primeira já entregue (e só uma termina a viagem).
     */
    Optional<DeliveryTrip> lockOutByStop(EstablishmentId establishmentId, DeliveryOrderId stop);

    /** Grava o fim da viagem, só se ela ainda estiver na rua. Verdadeiro se gravou. */
    boolean finish(DeliveryTrip finished);

    /** As viagens na rua (a coluna "Na rua" do painel), com o entregador e as paradas, das mais antigas. */
    List<DeliveryTripView> findOut(EstablishmentId establishmentId);
}
