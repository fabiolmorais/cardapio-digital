package br.com.cardapio.application.service.delivery;

import br.com.cardapio.application.port.out.delivery.DeliverySettingsPort;
import br.com.cardapio.application.port.out.delivery.StorefrontPort;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.account.model.Slug;
import br.com.cardapio.domain.delivery.exception.StorefrontNotFoundException;
import br.com.cardapio.domain.delivery.model.DeliverySettings;
import br.com.cardapio.domain.shared.exception.InvalidValueException;

/**
 * O restaurante do link do delivery: o slug diz qual, e o delivery precisa estar ligado. Slug inválido,
 * de restaurante desativado ou sem o delivery ligado dão a mesma resposta (404).
 */
final class Storefronts {

    private Storefronts() {
    }

    record Resolved(EstablishmentId establishmentId, DeliverySettings settings) {
    }

    static Resolved resolve(StorefrontPort storefronts, DeliverySettingsPort settings, String slug) {
        Slug parsed;
        try {
            parsed = new Slug(slug);
        } catch (InvalidValueException e) {
            throw new StorefrontNotFoundException();
        }
        EstablishmentId establishmentId = storefronts.findActiveBySlug(parsed)
                .orElseThrow(StorefrontNotFoundException::new);
        DeliverySettings found = settings.find(establishmentId)
                .filter(DeliverySettings::enabled)
                .orElseThrow(StorefrontNotFoundException::new);
        return new Resolved(establishmentId, found);
    }
}
