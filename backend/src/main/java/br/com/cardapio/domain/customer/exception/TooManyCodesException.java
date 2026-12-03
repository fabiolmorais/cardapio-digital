package br.com.cardapio.domain.customer.exception;

import br.com.cardapio.domain.shared.exception.DomainException;

/** 429: códigos demais para o mesmo celular em pouco tempo (cada código é uma mensagem paga). */
public class TooManyCodesException extends DomainException {

    public TooManyCodesException() {
        super("Já mandamos códigos demais para este celular. Espere meia hora e tente de novo.");
    }
}
