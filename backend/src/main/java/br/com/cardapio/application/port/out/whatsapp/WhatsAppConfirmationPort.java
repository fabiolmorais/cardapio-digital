package br.com.cardapio.application.port.out.whatsapp;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.shared.model.PhoneNumber;
import br.com.cardapio.domain.shared.model.TokenHash;
import br.com.cardapio.domain.whatsapp.model.WhatsAppConfirmation;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** As confirmações do celular pela mensagem do WhatsApp. */
public interface WhatsAppConfirmationPort {

    void insert(WhatsAppConfirmation confirmation);

    /** Quantas foram pedidas para este celular depois do instante. */
    long countSince(EstablishmentId establishmentId, PhoneNumber phone, Instant since);

    /** As que esperam a mensagem deste celular agora, da mais nova para a mais antiga. */
    List<WhatsAppConfirmation> findOpen(EstablishmentId establishmentId, PhoneNumber phone, Instant now);

    Optional<WhatsAppConfirmation> findByPollToken(EstablishmentId establishmentId, TokenHash pollTokenHash);

    /** Grava a mensagem que chegou, só se ainda não tinha chegado. */
    boolean markConfirmed(WhatsAppConfirmation confirmed);

    /** Grava que a tela abriu a sessão, só se ainda não tinha aberto (uma vez só). */
    boolean markClaimed(WhatsAppConfirmation claimed);
}
