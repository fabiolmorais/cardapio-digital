package br.com.cardapio.application.port.out.customer;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.customer.model.CustomerAddress;
import br.com.cardapio.domain.customer.model.CustomerAddressId;
import br.com.cardapio.domain.customer.model.CustomerId;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Os endereços de entrega salvos pelos clientes (ADR 0016, seção 5). */
public interface CustomerAddressPort {

    /** Os endereços ativos do cliente, do usado por último para o mais antigo. */
    List<CustomerAddress> findActive(EstablishmentId establishmentId, CustomerId customerId);

    /** Só o endereço ativo deste cliente: o de outro cliente (ou removido) não existe. */
    Optional<CustomerAddress> find(EstablishmentId establishmentId, CustomerId customerId, CustomerAddressId id);

    void save(CustomerAddress address);

    /** O restaurante mudou o ponto de saída: as distâncias guardadas dele saem. */
    int clearRouteDistances(EstablishmentId establishmentId);

    /**
     * Os pinos confirmados antes do corte saem, com a distância (os 30 dias dos termos do Google). Vale
     * para todos os restaurantes: é a tarefa agendada de retenção, que não devolve nenhum dado.
     */
    int forgetPinsConfirmedBefore(Instant cutoff);
}
