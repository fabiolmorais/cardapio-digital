package br.com.cardapio.application.port.in.delivery;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.delivery.model.DeliveryFeeBand;
import br.com.cardapio.domain.shared.model.GeoPoint;

import java.util.List;
import java.util.Objects;

/** @param origin o ponto de saída confirmado no mapa; null enquanto não marcou */
public record UpdateDeliveryAreaCommand(EstablishmentId establishmentId, boolean delivers, GeoPoint origin,
                                        List<DeliveryFeeBand> bands) {

    public UpdateDeliveryAreaCommand {
        Objects.requireNonNull(establishmentId);
        bands = bands == null ? List.of() : List.copyOf(bands);
    }
}
