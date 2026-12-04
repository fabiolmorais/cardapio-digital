package br.com.cardapio.domain.delivery.exception;

import br.com.cardapio.domain.shared.exception.DomainException;

/** 422: o serviço de CEP, de geocodificação ou de rotas não respondeu (ou não está configurado). */
public class GeoServiceUnavailableException extends DomainException {

    public GeoServiceUnavailableException() {
        super("Não conseguimos consultar o mapa agora. Tente de novo em instantes.");
    }
}
