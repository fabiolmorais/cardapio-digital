package br.com.cardapio.application.port.in.delivery;

import br.com.cardapio.domain.shared.event.DomainEvent;

/** Os avisos do pedido para o cliente pelo WhatsApp do restaurante (ADR 0016, seção 11). */
public interface NotifyDeliveryCustomerUseCase {

    /** Avisa o cliente se o evento for de um pedido de delivery que ele precisa saber. */
    void notify(DomainEvent event);
}
