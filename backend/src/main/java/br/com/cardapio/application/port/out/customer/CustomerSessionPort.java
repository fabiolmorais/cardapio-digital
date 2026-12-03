package br.com.cardapio.application.port.out.customer;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.customer.model.CustomerSession;
import br.com.cardapio.domain.shared.model.TokenHash;

import java.util.Optional;

/** Os celulares identificados dos clientes do delivery. */
public interface CustomerSessionPort {

    void insert(CustomerSession session);

    /** A sessão deste restaurante com este token, vencida ou não (quem chama confere a validade). */
    Optional<CustomerSession> findByToken(EstablishmentId establishmentId, TokenHash tokenHash);

    /** "Não é você?": esquece o celular. */
    void delete(EstablishmentId establishmentId, TokenHash tokenHash);
}
