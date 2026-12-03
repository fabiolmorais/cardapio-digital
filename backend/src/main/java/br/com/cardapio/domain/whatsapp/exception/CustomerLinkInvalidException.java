package br.com.cardapio.domain.whatsapp.exception;

import br.com.cardapio.domain.shared.exception.DomainException;

/** 422: o link do WhatsApp venceu ou já foi usado; o cliente confirma o celular de outro jeito. */
public class CustomerLinkInvalidException extends DomainException {

    public CustomerLinkInvalidException() {
        super("Este link já foi usado ou venceu. Confirme o seu celular para pedir.");
    }
}
