package br.com.cardapio.application.port.out.delivery;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.delivery.model.DeliveryArea;

import java.util.Optional;

/** Onde o restaurante entrega: o ponto de saída e as faixas de taxa (ADR 0016, seção 4). */
public interface DeliveryAreaPort {

    Optional<DeliveryArea> find(EstablishmentId establishmentId);

    /** Grava a área com as faixas, trocadas inteiras. */
    void save(DeliveryArea area);
}
