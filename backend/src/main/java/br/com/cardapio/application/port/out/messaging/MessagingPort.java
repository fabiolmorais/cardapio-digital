package br.com.cardapio.application.port.out.messaging;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.shared.model.PhoneNumber;

/**
 * As mensagens para o cliente, em nome do restaurante (ADR 0016, seção 11): pelo WhatsApp do
 * restaurante (Cloud API da Meta) ou, no desenvolvimento e nos testes, pela caixa de saída local.
 */
public interface MessagingPort {

    /**
     * Envia o texto para o celular, pelo número do restaurante. Sem envio configurado, sem o número
     * conectado ou com a Meta recusando, lança MessagingUnavailableException: o cliente vê a frase.
     *
     * @param phoneNumberId o número do restaurante na Meta; null se ele não conectou o WhatsApp (só a
     *                      caixa de saída local envia assim)
     */
    void send(EstablishmentId establishmentId, String phoneNumberId, PhoneNumber to, String text);
}
