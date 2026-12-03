package br.com.cardapio.application.port.out.customer;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.customer.model.Customer;
import br.com.cardapio.domain.customer.model.CustomerId;
import br.com.cardapio.domain.shared.model.PhoneNumber;

import java.util.Optional;

/** Os clientes do delivery de um restaurante (ADR 0016, seção 3). */
public interface CustomerPort {

    Optional<Customer> findByPhone(EstablishmentId establishmentId, PhoneNumber phone);

    Optional<Customer> findById(EstablishmentId establishmentId, CustomerId id);

    /** Grava o cliente novo, ou o nome e a última visita do que já existe. */
    void save(Customer customer);
}
