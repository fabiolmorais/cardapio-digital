package br.com.cardapio.domain.customer.exception;

import br.com.cardapio.domain.shared.exception.DomainException;

/** 422: o pino do endereço venceu (30 dias) e precisa ser confirmado de novo. */
public class PinExpiredException extends DomainException {

    public PinExpiredException() {
        super("Confirme no mapa onde entregar.");
    }
}
