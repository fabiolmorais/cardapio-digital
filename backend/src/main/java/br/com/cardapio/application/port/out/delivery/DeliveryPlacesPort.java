package br.com.cardapio.application.port.out.delivery;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.floor.model.DiningTable;
import br.com.cardapio.domain.floor.model.DiningTableId;
import br.com.cardapio.domain.floor.model.SectorId;
import br.com.cardapio.domain.floor.model.TableKind;

import java.util.Optional;

/**
 * O setor Delivery e os lugares Delivery e Retirada (ADR 0016): um de cada por restaurante,
 * criados pelo sistema. Os "ensure" são idempotentes: se já existe, devolvem o que existe (os
 * índices únicos do banco decidem quando duas gravações chegam juntas).
 */
public interface DeliveryPlacesPort {

    /** O setor Delivery do restaurante: o que já existe, ou este novo. */
    SectorId ensureSector(EstablishmentId establishmentId, SectorId candidate, String name);

    /** O lugar deste tipo (delivery ou retirada) do restaurante: o que já existe, ou este novo. */
    DiningTableId ensurePlace(DiningTable place);

    /** O lugar deste tipo, se o delivery já foi ligado alguma vez. */
    Optional<DiningTableId> find(EstablishmentId establishmentId, TableKind kind);
}
