package br.com.cardapio.application.port.in.delivery;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.delivery.model.DeliveryArea;
import br.com.cardapio.domain.shared.model.GeoPoint;

/** A entrega na gestão do delivery: de onde o motoboy sai e as faixas de taxa (ADR 0016, seção 4). */
public interface ManageDeliveryAreaUseCase {

    /** A área do restaurante; os padrões (só retirada) se nunca mexeu. */
    DeliveryArea get(EstablishmentId establishmentId);

    /** Troca a área; se o ponto de saída mudou, as distâncias guardadas dos endereços saem. */
    DeliveryArea update(UpdateDeliveryAreaCommand command);

    /** O ponto aproximado do endereço escrito, para o pino do restaurante começar perto. */
    GeoPoint locate(EstablishmentId establishmentId, String address);
}
