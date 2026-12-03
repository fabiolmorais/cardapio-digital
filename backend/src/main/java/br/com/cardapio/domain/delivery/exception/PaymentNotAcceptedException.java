package br.com.cardapio.domain.delivery.exception;

import br.com.cardapio.domain.shared.exception.DomainException;

/** 422: a forma de pagamento não é aceita, ou o troco não faz sentido. */
public class PaymentNotAcceptedException extends DomainException {

    public PaymentNotAcceptedException(String message) {
        super(message);
    }
}
