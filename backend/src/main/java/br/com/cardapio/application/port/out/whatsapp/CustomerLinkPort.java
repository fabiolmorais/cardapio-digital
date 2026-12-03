package br.com.cardapio.application.port.out.whatsapp;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.shared.model.TokenHash;
import br.com.cardapio.domain.whatsapp.model.CustomerLink;

import java.util.Optional;

/** Os links de uso único da resposta automática. */
public interface CustomerLinkPort {

    void insert(CustomerLink link);

    Optional<CustomerLink> findByToken(EstablishmentId establishmentId, TokenHash tokenHash);

    /** Marca o link como usado, só se ninguém usou antes. false: já tinha sido usado. */
    boolean markUsed(CustomerLink used);
}
