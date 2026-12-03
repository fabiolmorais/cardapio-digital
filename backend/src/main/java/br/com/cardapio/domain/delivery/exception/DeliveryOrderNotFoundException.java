package br.com.cardapio.domain.delivery.exception;

import br.com.cardapio.domain.shared.exception.NotFoundException;

/** 404: o pedido não existe (o token da página do pedido está errado). */
public class DeliveryOrderNotFoundException extends NotFoundException {

    public DeliveryOrderNotFoundException() {
        super("Pedido não encontrado");
    }
}
