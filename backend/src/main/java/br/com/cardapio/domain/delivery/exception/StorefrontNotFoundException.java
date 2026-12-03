package br.com.cardapio.domain.delivery.exception;

import br.com.cardapio.domain.shared.exception.NotFoundException;

/** 404: o link do delivery não existe, ou o restaurante não tem o delivery ligado. */
public class StorefrontNotFoundException extends NotFoundException {

    public StorefrontNotFoundException() {
        super("Restaurante não encontrado");
    }
}
