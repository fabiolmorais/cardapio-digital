package br.com.cardapio.application.port.in.delivery;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.call.model.PaymentMethod;
import br.com.cardapio.domain.delivery.model.DeliveryFeeBand;
import br.com.cardapio.domain.shared.model.GeoPoint;
import br.com.cardapio.domain.shared.model.Money;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * @param origin        o ponto de saída confirmado no mapa; null enquanto não marcou
 * @param minimumOrder  o valor mínimo dos itens para entregar; zero sem mínimo
 * @param payOnDelivery as formas de pagamento aceitas na entrega
 */
public record UpdateDeliveryAreaCommand(EstablishmentId establishmentId, boolean delivers, GeoPoint origin,
                                        List<DeliveryFeeBand> bands, Money minimumOrder,
                                        Set<PaymentMethod> payOnDelivery) {

    public UpdateDeliveryAreaCommand {
        Objects.requireNonNull(establishmentId);
        bands = bands == null ? List.of() : List.copyOf(bands);
        minimumOrder = minimumOrder == null ? Money.ZERO : minimumOrder;
        payOnDelivery = payOnDelivery == null ? Set.of() : Set.copyOf(payOnDelivery);
    }
}
