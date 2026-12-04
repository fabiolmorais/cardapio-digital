package br.com.cardapio.application.port.in.billing;

import br.com.cardapio.application.port.shared.PageQuery;
import br.com.cardapio.application.port.shared.ResultPage;
import br.com.cardapio.domain.account.model.EstablishmentId;

public interface GetDeliveryBillingUseCase {

    /** O período aberto, a estimativa até agora e se há fatura vencida. */
    DeliveryBillingOverview get(EstablishmentId establishmentId);

    /** As faturas fechadas, da mais recente para a mais antiga. */
    ResultPage<DeliveryInvoiceView> invoices(EstablishmentId establishmentId, PageQuery query);
}
