package br.com.cardapio.application.port.in.delivery;

import java.util.Optional;

/** "Confirmar pelo WhatsApp" (ADR 0016, seção 3): o cliente manda a mensagem pronta do próprio celular. */
public interface ConfirmPhoneByWhatsAppUseCase {

    /** Prepara a mensagem com o código; a tela abre o WhatsApp com ela. */
    WhatsAppConfirmationStarted start(String slug, String phone, String name);

    /**
     * A mensagem chegou? Chegou, abre a sessão de 90 dias (uma vez só); ainda não, vazio. Vencida ou
     * já usada, WhatsAppConfirmationExpiredException.
     */
    Optional<CustomerSessionStarted> poll(String slug, String pollToken);
}
