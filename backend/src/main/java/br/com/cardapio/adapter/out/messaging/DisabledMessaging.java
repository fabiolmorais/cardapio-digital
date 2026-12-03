package br.com.cardapio.adapter.out.messaging;

import br.com.cardapio.application.port.out.messaging.MessagingPort;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.customer.exception.MessagingUnavailableException;
import br.com.cardapio.domain.shared.model.PhoneNumber;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Sem envio de mensagens configurado (o padrão; o WhatsApp liga com app.messaging.provider=whatsapp):
 * nada sai, e o cliente vê que a confirmação por código ainda não está disponível.
 */
@Component
@ConditionalOnProperty(prefix = "app.messaging", name = "provider", havingValue = "none", matchIfMissing = true)
class DisabledMessaging implements MessagingPort {

    @Override
    public void send(EstablishmentId establishmentId, String phoneNumberId, PhoneNumber to, String text) {
        throw new MessagingUnavailableException();
    }
}
