package br.com.cardapio.domain.whatsapp.exception;

import br.com.cardapio.domain.shared.exception.ConflictException;

/** 409: o número já está conectado a outro restaurante. */
public class WhatsAppNumberTakenException extends ConflictException {

    public WhatsAppNumberTakenException() {
        super("Este número de WhatsApp já está conectado a outro restaurante.");
    }
}
