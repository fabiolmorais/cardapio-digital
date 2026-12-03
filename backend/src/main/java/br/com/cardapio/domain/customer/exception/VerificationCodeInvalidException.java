package br.com.cardapio.domain.customer.exception;

import br.com.cardapio.domain.shared.exception.DomainException;

/** 422: o código está errado, venceu ou passou das tentativas. */
public class VerificationCodeInvalidException extends DomainException {

    public VerificationCodeInvalidException() {
        super("Código errado ou vencido. Confira os números ou peça outro código.");
    }
}
