package br.com.cardapio.domain.customer.exception;

import br.com.cardapio.domain.shared.exception.DomainException;

/** 422: para pedir, o celular precisa estar confirmado (ou a confirmação venceu). */
public class CustomerNotIdentifiedException extends DomainException {

    public CustomerNotIdentifiedException() {
        super("Confirme o seu celular para enviar o pedido.");
    }
}
