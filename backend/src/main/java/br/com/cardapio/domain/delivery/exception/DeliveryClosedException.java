package br.com.cardapio.domain.delivery.exception;

import br.com.cardapio.domain.shared.exception.DomainException;

/** 422: o delivery está desligado, pausado ou fora do horário. */
public class DeliveryClosedException extends DomainException {

    public DeliveryClosedException() {
        super("O restaurante não está aceitando pedidos agora.");
    }
}
