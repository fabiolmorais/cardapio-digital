package br.com.cardapio.application.port.out.delivery;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.account.model.Slug;

import java.util.Optional;

/** O restaurante do link de delivery (ohchefe.app.br/{slug}/pedir). */
public interface StorefrontPort {

    /** O restaurante ativo com este slug. O slug é único no sistema, por isso a consulta é global. */
    Optional<EstablishmentId> findActiveBySlug(Slug slug);

    /** O slug do restaurante, para montar o link do cardápio (a resposta automática do WhatsApp). */
    Slug slugOf(EstablishmentId establishmentId);
}
