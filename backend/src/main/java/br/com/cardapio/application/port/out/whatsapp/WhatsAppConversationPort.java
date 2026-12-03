package br.com.cardapio.application.port.out.whatsapp;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.shared.model.PhoneNumber;
import br.com.cardapio.domain.whatsapp.model.WhatsAppConversation;

import java.util.Optional;

/** A conversa de cada celular com o restaurante (só os horários). */
public interface WhatsAppConversationPort {

    Optional<WhatsAppConversation> find(EstablishmentId establishmentId, PhoneNumber phone);

    /** Grava, uma linha por celular em cada restaurante. */
    void save(WhatsAppConversation conversation);
}
