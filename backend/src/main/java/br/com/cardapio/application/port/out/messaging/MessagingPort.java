package br.com.cardapio.application.port.out.messaging;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.shared.model.PhoneNumber;

/**
 * As mensagens para o cliente, em nome do restaurante (ADR 0016, seção 11). Na D1.4, pelo WhatsApp
 * do restaurante; até lá, a caixa de saída local (só no desenvolvimento e nos testes).
 */
public interface MessagingPort {

    /**
     * Envia o texto para o celular. Sem envio configurado, lança MessagingUnavailableException: o
     * cliente vê a frase, e nada sai.
     */
    void send(EstablishmentId establishmentId, PhoneNumber to, String text);
}
