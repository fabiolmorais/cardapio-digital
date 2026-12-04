package br.com.cardapio.domain.customer.exception;

import br.com.cardapio.domain.shared.exception.DomainException;

/** 422: o cliente chegou ao limite de endereços salvos. */
public class TooManyAddressesException extends DomainException {

    public TooManyAddressesException() {
        super("Você já tem 10 endereços salvos. Remova um para salvar outro.");
    }
}
