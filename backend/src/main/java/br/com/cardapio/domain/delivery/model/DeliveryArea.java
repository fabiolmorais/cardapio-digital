package br.com.cardapio.domain.delivery.model;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.shared.exception.InvalidValueException;
import br.com.cardapio.domain.shared.model.GeoPoint;
import br.com.cardapio.domain.shared.model.Money;

import java.time.Instant;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Onde o restaurante entrega (ADR 0016, seção 4): de onde o motoboy sai e as faixas de taxa pela
 * distância da rota. Fora da última faixa, não entrega. A retirada não depende disto.
 *
 * @param delivers o restaurante entrega (além da retirada); exige o ponto de saída e uma faixa
 * @param origin   de onde o motoboy sai, confirmado no mapa pelo dono
 * @param bands    as faixas, da mais perto para a mais longe
 * @param minimumOrder  o valor mínimo dos itens para entregar (zero, sem mínimo); a retirada não tem
 * @param payOnDelivery as formas de pagamento aceitas na entrega; pelo menos uma para entregar
 */
public record DeliveryArea(
        DeliveryAreaId id,
        EstablishmentId establishmentId,
        boolean delivers,
        GeoPoint origin,
        List<DeliveryFeeBand> bands,
        Money minimumOrder,
        Set<PaymentMethod> payOnDelivery,
        Instant updatedAt
) {

    public static final int MAX_BANDS = 10;
    /** R$ 1.000,00: acima disso é engano de digitação. */
    public static final long MAX_MINIMUM_ORDER_CENTS = 100_000;

    public DeliveryArea {
        Objects.requireNonNull(id);
        Objects.requireNonNull(establishmentId);
        Objects.requireNonNull(updatedAt);
        minimumOrder = minimumOrder == null ? Money.ZERO : minimumOrder;
        payOnDelivery = payOnDelivery == null || payOnDelivery.isEmpty() ? Set.of()
                : Collections.unmodifiableSet(EnumSet.copyOf(payOnDelivery));
        if (minimumOrder.cents() > MAX_MINIMUM_ORDER_CENTS) {
            throw new InvalidValueException("O pedido mínimo vai até R$ 1.000,00");
        }
        bands = bands == null ? List.of()
                : bands.stream().sorted(Comparator.comparingInt(DeliveryFeeBand::upToMeters)).toList();
        if (bands.size() > MAX_BANDS) {
            throw new InvalidValueException("São até " + MAX_BANDS + " faixas de entrega");
        }
        for (int i = 1; i < bands.size(); i++) {
            if (bands.get(i).upToMeters() == bands.get(i - 1).upToMeters()) {
                throw new InvalidValueException("Duas faixas com a mesma distância: junte as duas");
            }
        }
        if (delivers && origin == null) {
            throw new InvalidValueException("Para entregar, marque no mapa de onde o motoboy sai");
        }
        if (delivers && bands.isEmpty()) {
            throw new InvalidValueException("Para entregar, crie pelo menos uma faixa de entrega");
        }
        if (delivers && payOnDelivery.isEmpty()) {
            throw new InvalidValueException("Para entregar, escolha pelo menos uma forma de pagamento na entrega");
        }
    }

    /** Um restaurante que ainda não mexeu: só retirada; sem pedido mínimo e com as três formas. */
    public static DeliveryArea defaults(EstablishmentId establishmentId, Instant now) {
        return new DeliveryArea(DeliveryAreaId.newId(), establishmentId, false, null, List.of(), Money.ZERO,
                EnumSet.allOf(PaymentMethod.class), now);
    }

    public DeliveryArea update(boolean newDelivers, GeoPoint newOrigin, List<DeliveryFeeBand> newBands,
                               Money newMinimumOrder, Set<PaymentMethod> newPayOnDelivery, Instant now) {
        return new DeliveryArea(id, establishmentId, newDelivers, newOrigin, newBands, newMinimumOrder,
                newPayOnDelivery, now);
    }

    /** Os itens não chegam ao pedido mínimo da entrega. */
    public boolean belowMinimum(Money itemsTotal) {
        return itemsTotal.compareTo(minimumOrder) < 0;
    }

    /** O ponto de saída mudou: as distâncias guardadas deixam de valer (ADR 0016, seção 4). */
    public boolean originChangedFrom(DeliveryArea before) {
        return !Objects.equals(origin, before.origin);
    }

    /** A taxa para esta distância pela rota; vazio fora da área (ou se o restaurante não entrega). */
    public Optional<Money> feeFor(int routeDistanceMeters) {
        if (!delivers) {
            return Optional.empty();
        }
        return bands.stream().filter(b -> routeDistanceMeters <= b.upToMeters()).findFirst()
                .map(DeliveryFeeBand::fee);
    }

    /** O fim da área, para a mensagem "entregamos até 6 km". */
    public int reachMeters() {
        return bands.isEmpty() ? 0 : bands.getLast().upToMeters();
    }
}
