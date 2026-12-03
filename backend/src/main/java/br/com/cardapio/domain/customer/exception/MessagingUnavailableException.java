package br.com.cardapio.domain.customer.exception;

import br.com.cardapio.domain.shared.exception.DomainException;

/** 422: o envio de mensagens não está configurado (o WhatsApp do restaurante chega na D1.4). */
public class MessagingUnavailableException extends DomainException {

    public MessagingUnavailableException() {
        super("A confirmação por código ainda não está disponível. Tente mais tarde.");
    }
}
