package br.com.cardapio.application.port.out.whatsapp;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.whatsapp.model.WhatsAppAccount;

import java.util.Optional;

/** O WhatsApp de cada restaurante: o número conectado e a resposta automática. */
public interface WhatsAppAccountPort {

    Optional<WhatsAppAccount> find(EstablishmentId establishmentId);

    /**
     * O restaurante dono deste número na Meta. É a única consulta sem o restaurante: é o aviso da Meta
     * que diz o número, e o número diz o restaurante (o mesmo número não serve a dois).
     */
    Optional<WhatsAppAccount> findByPhoneNumberId(String phoneNumberId);

    void save(WhatsAppAccount account);
}
