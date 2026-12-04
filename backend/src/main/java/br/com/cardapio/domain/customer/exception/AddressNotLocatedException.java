package br.com.cardapio.domain.customer.exception;

import br.com.cardapio.domain.shared.exception.DomainException;

/** 422: a geocodificação não achou o endereço. */
public class AddressNotLocatedException extends DomainException {

    public AddressNotLocatedException() {
        super("Não achamos esse endereço no mapa. Confira a rua e o número.");
    }
}
