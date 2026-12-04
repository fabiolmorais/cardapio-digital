package br.com.cardapio.application.port.in.billing;

import br.com.cardapio.domain.account.model.EstablishmentId;

public interface ChangeBillingDayUseCase {

    /** Escolhe o dia do fechamento (1 a 28); com o período aberto, vale a partir do próximo fechamento. */
    DeliveryBillingOverview change(EstablishmentId establishmentId, int day);
}
