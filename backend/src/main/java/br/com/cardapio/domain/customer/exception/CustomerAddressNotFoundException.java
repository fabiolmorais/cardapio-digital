package br.com.cardapio.domain.customer.exception;

import br.com.cardapio.domain.shared.exception.NotFoundException;

/** 404: o endereço não existe, foi removido ou é de outro cliente. */
public class CustomerAddressNotFoundException extends NotFoundException {

    public CustomerAddressNotFoundException() {
        super("Endereço não encontrado");
    }
}
