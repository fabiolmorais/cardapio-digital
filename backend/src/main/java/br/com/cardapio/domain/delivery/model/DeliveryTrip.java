package br.com.cardapio.domain.delivery.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.account.model.Membership;
import br.com.cardapio.domain.account.model.MembershipId;
import br.com.cardapio.domain.account.model.Role;
import br.com.cardapio.domain.account.model.UserId;
import br.com.cardapio.domain.delivery.exception.DeliveryOrderStateException;
import br.com.cardapio.domain.shared.exception.InvalidValueException;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * A viagem do entregador (ADR 0016, seção 6; RF47, etapa D3.2): os pedidos de entrega prontos que um
 * entregador leva juntos, na ordem das paradas. A equipe monta no painel e a viagem sai de uma vez: todos
 * os pedidos saem para a entrega no mesmo instante. Ela termina quando a última parada termina.
 *
 * @param courierId   o vínculo do entregador com o restaurante
 * @param assembledBy quem montou a viagem no painel
 * @param stops       os pedidos, na ordem das paradas
 * @param finishedAt  quando a última parada terminou; null na rua
 */
public record DeliveryTrip(
        DeliveryTripId id,
        EstablishmentId establishmentId,
        MembershipId courierId,
        UserId assembledBy,
        List<DeliveryOrderId> stops,
        DeliveryTripStatus status,
        Instant dispatchedAt,
        Instant finishedAt
) {

    /** As paradas de uma viagem: uma moto não leva mais que isso de uma vez. */
    public static final int MAX_STOPS = 10;

    public DeliveryTrip {
        Objects.requireNonNull(id);
        Objects.requireNonNull(establishmentId);
        Objects.requireNonNull(courierId);
        Objects.requireNonNull(assembledBy);
        Objects.requireNonNull(status);
        Objects.requireNonNull(dispatchedAt);
        stops = List.copyOf(stops);
        if (stops.isEmpty()) {
            throw new IllegalArgumentException("A viagem tem ao menos uma parada");
        }
        if ((status == DeliveryTripStatus.FINISHED) != (finishedAt != null)) {
            throw new IllegalArgumentException("Só a viagem terminada tem a hora do fim");
        }
    }

    /**
     * Monta a viagem com o entregador e os pedidos na ordem das paradas. O entregador precisa estar ativo
     * neste restaurante; os pedidos, prontos, de entrega e deste restaurante, sem repetir. Quem chama faz
     * cada pedido sair ({@link DeliveryOrder#dispatch}) no mesmo instante.
     */
    public static DeliveryTrip dispatch(EstablishmentId establishmentId, Membership courier, List<DeliveryOrder> stops,
                                        UserId by, Instant now) {
        if (!courier.establishmentId().equals(establishmentId) || courier.role() != Role.COURIER
                || !courier.active()) {
            throw new InvalidValueException("Escolha um entregador ativo da equipe");
        }
        if (stops.isEmpty()) {
            throw new InvalidValueException("Marque ao menos um pedido para a viagem");
        }
        if (stops.size() > MAX_STOPS) {
            throw new InvalidValueException("Uma viagem leva até " + MAX_STOPS + " pedidos");
        }
        if (new HashSet<>(stops.stream().map(DeliveryOrder::id).toList()).size() != stops.size()) {
            throw new InvalidValueException("Cada pedido entra uma vez na viagem");
        }
        for (DeliveryOrder order : stops) {
            if (!order.establishmentId().equals(establishmentId)) {
                throw new IllegalArgumentException("O pedido é de outro restaurante");
            }
            if (order.kind() != DeliveryKind.DELIVERY) {
                throw new DeliveryOrderStateException("A retirada não entra na viagem do entregador");
            }
            if (order.status() != DeliveryStatus.READY) {
                throw new DeliveryOrderStateException("Só pedidos prontos saem na viagem. Atualize a tela.");
            }
        }
        return new DeliveryTrip(DeliveryTripId.newId(), establishmentId, courier.id(), by,
                stops.stream().map(DeliveryOrder::id).toList(), DeliveryTripStatus.OUT, now, null);
    }

    /**
     * A viagem com as paradas como estão agora: se todas terminaram (a última foi entregue), ela termina
     * neste instante; senão, continua na rua.
     */
    public DeliveryTrip finishIfDone(List<DeliveryOrder> current, Instant now) {
        if (status == DeliveryTripStatus.FINISHED) {
            return this;
        }
        Map<DeliveryOrderId, DeliveryOrder> byId = current.stream()
                .collect(Collectors.toMap(DeliveryOrder::id, Function.identity(), (a, b) -> a));
        boolean done = stops.stream().allMatch(stop -> byId.containsKey(stop) && byId.get(stop).status().isFinished());
        return done ? new DeliveryTrip(id, establishmentId, courierId, assembledBy, stops, DeliveryTripStatus.FINISHED,
                dispatchedAt, now) : this;
    }
}
