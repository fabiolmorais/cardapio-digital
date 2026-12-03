package br.com.cardapio.domain.delivery.exception;

import br.com.cardapio.domain.shared.exception.ConflictException;

/** 409: um item da sacola não vai no delivery (o restaurante marcou "só no salão" depois que ele entrou). */
public class NotForDeliveryException extends ConflictException {

    public NotForDeliveryException(String productName) {
        super(productName + " não está disponível no delivery. Tire da sacola para enviar o pedido.");
    }
}
