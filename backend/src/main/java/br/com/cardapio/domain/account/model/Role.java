package br.com.cardapio.domain.account.model;

public enum Role {
    OWNER,
    MANAGER,
    STAFF,
    KITCHEN,
    /** O entregador (ADR 0016): no celular dele, só as próprias entregas daquele restaurante. */
    COURIER
}
