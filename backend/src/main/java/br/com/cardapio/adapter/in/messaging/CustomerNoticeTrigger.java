package br.com.cardapio.adapter.in.messaging;

import br.com.cardapio.application.port.in.delivery.NotifyDeliveryCustomerUseCase;
import br.com.cardapio.domain.shared.event.DomainEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Manda os avisos do pedido ao cliente pelo WhatsApp depois que a mudança foi gravada (AFTER_COMMIT),
 * numa thread virtual: o aceite da equipe não espera a Meta. Como o push da equipe, o evento chega da
 * instância que fez a mudança (e não do LISTEN do Postgres): cada aviso sai uma vez só.
 */
@Component
class CustomerNoticeTrigger {

    private static final Logger LOG = LoggerFactory.getLogger(CustomerNoticeTrigger.class);

    private final NotifyDeliveryCustomerUseCase notifyCustomer;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    CustomerNoticeTrigger(NotifyDeliveryCustomerUseCase notifyCustomer) {
        this.notifyCustomer = notifyCustomer;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    void on(DomainEvent event) {
        executor.execute(() -> {
            try {
                notifyCustomer.notify(event);
            } catch (RuntimeException e) {
                // O aviso é um extra: falhar aqui não desfaz o pedido (o cliente vê tudo na página dele).
                LOG.warn("Falha ao avisar o cliente pelo WhatsApp: {}", e.getClass().getSimpleName());
            }
        });
    }
}
