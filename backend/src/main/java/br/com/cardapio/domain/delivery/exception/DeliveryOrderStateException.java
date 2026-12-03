package br.com.cardapio.domain.delivery.exception;

import br.com.cardapio.domain.shared.exception.ConflictException;

/** 409: o pedido de delivery já passou deste passo (outra pessoa respondeu, ou ele já terminou). */
public class DeliveryOrderStateException extends ConflictException {

    public DeliveryOrderStateException(String message) {
        super(message);
    }
}
