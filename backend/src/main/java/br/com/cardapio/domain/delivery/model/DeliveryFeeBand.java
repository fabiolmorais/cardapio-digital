package br.com.cardapio.domain.delivery.model;

import br.com.cardapio.domain.shared.exception.InvalidValueException;
import br.com.cardapio.domain.shared.model.Money;

import java.util.Objects;

/**
 * Uma faixa da taxa de entrega (ADR 0016, seção 4): até tantos metros pela rota, a taxa é tanto.
 * Taxa zero é entrega grátis.
 */
public record DeliveryFeeBand(int upToMeters, Money fee) {

    public static final int MIN_METERS = 100;
    public static final int MAX_METERS = 50_000;
    public static final Money MAX_FEE = Money.ofCents(20_000);

    public DeliveryFeeBand {
        Objects.requireNonNull(fee);
        if (upToMeters < MIN_METERS || upToMeters > MAX_METERS) {
            throw new InvalidValueException("A distância de cada faixa vai de 0,1 a 50 km");
        }
        if (fee.compareTo(MAX_FEE) > 0) {
            throw new InvalidValueException("A taxa de entrega vai até R$ 200,00");
        }
    }
}
