package br.com.cardapio.domain.customer.exception;

import br.com.cardapio.domain.shared.exception.DomainException;

/** 422: o CEP não existe no serviço de CEP. */
public class PostalCodeNotFoundException extends DomainException {

    public PostalCodeNotFoundException() {
        super("Não encontramos esse CEP. Confira os números.");
    }
}
