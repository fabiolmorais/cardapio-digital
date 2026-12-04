package br.com.cardapio.domain.delivery.exception;

import br.com.cardapio.domain.shared.exception.DomainException;
import br.com.cardapio.domain.shared.model.Money;

/** 422: os itens não chegam ao pedido mínimo da entrega. */
public class BelowMinimumOrderException extends DomainException {

    public BelowMinimumOrderException(Money minimum) {
        super("O pedido mínimo para entrega é de R$ " + reais(minimum) + ", sem a taxa");
    }

    private static String reais(Money money) {
        long cents = money.cents();
        return String.format("%d,%02d", cents / 100, cents % 100);
    }
}
