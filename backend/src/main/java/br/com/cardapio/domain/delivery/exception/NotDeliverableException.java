package br.com.cardapio.domain.delivery.exception;

import br.com.cardapio.domain.shared.exception.DomainException;

/** 422: o restaurante não entrega neste endereço agora (fora da área, sem caminho, ou só retirada). */
public class NotDeliverableException extends DomainException {

    public NotDeliverableException(String message) {
        super(message);
    }
}
