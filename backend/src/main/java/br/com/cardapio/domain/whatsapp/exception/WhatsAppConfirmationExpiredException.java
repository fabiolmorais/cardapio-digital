package br.com.cardapio.domain.whatsapp.exception;

import br.com.cardapio.domain.shared.exception.DomainException;

/** 422: a mensagem não chegou a tempo (10 minutos), ou a confirmação já foi usada. */
public class WhatsAppConfirmationExpiredException extends DomainException {

    public WhatsAppConfirmationExpiredException() {
        super("A confirmação venceu. Peça de novo.");
    }
}
