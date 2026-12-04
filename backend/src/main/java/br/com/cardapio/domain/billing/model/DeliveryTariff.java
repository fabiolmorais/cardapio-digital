package br.com.cardapio.domain.billing.model;

import br.com.cardapio.domain.shared.model.Money;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Uma tarifa do delivery (ADR 0017), que vale a partir de uma data: o preço por pedido aceito e os
 * mínimos do período, com plano de salão e no plano Delivery.
 */
public record DeliveryTariff(LocalDate validFrom, Money perOrder, Money minimumWithFloorPlan,
                             Money minimumDeliveryPlan) {

    public DeliveryTariff {
        Objects.requireNonNull(validFrom, "início da tarifa é obrigatório");
        Objects.requireNonNull(perOrder, "preço por pedido é obrigatório");
        Objects.requireNonNull(minimumWithFloorPlan, "mínimo com plano de salão é obrigatório");
        Objects.requireNonNull(minimumDeliveryPlan, "mínimo do plano Delivery é obrigatório");
        if (perOrder.isZero()) {
            throw new IllegalArgumentException("O preço por pedido precisa ser maior que zero");
        }
    }

    /** A tarifa que vale no dia (a de início mais recente até ele). */
    public static DeliveryTariff validOn(List<DeliveryTariff> tariffs, LocalDate day) {
        return tariffs.stream()
                .filter(t -> !t.validFrom().isAfter(day))
                .max(Comparator.comparing(DeliveryTariff::validFrom))
                .orElseThrow(() -> new IllegalStateException("sem tarifa do delivery em " + day));
    }

    public Money minimum(boolean deliveryPlan) {
        return deliveryPlan ? minimumDeliveryPlan : minimumWithFloorPlan;
    }
}
