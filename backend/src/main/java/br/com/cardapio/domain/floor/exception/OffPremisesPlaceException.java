package br.com.cardapio.domain.floor.exception;

import br.com.cardapio.domain.shared.exception.DomainException;

/**
 * 422: o delivery e a retirada são lugares do sistema (ADR 0016): não se editam em Mesas e QR
 * Codes, não têm QR Code e não recebem pedido do garçom, rodízio nem comanda de outro lugar.
 */
public class OffPremisesPlaceException extends DomainException {

    public static final String MESSAGE = "O delivery e a retirada são lugares do sistema e não aceitam isso";

    public OffPremisesPlaceException() {
        super(MESSAGE);
    }

    public OffPremisesPlaceException(String message) {
        super(message);
    }
}
