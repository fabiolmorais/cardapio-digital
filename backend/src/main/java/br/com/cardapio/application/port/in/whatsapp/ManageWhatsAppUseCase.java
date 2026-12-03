package br.com.cardapio.application.port.in.whatsapp;

import br.com.cardapio.domain.account.model.EstablishmentId;

/** O WhatsApp do restaurante na gestão: a conexão do número e a resposta automática. */
public interface ManageWhatsAppUseCase {

    WhatsAppView get(EstablishmentId establishmentId);

    /** Liga ou desliga a resposta automática e troca o texto (vazio volta ao padrão). */
    WhatsAppView updateAutoReply(EstablishmentId establishmentId, boolean autoReply, String replyText);

    /**
     * Conecta o número da Meta ao restaurante. Na publicação, quem chama é o cadastro da Meta dentro da
     * gestão (Embedded Signup); até lá, só a conexão manual do desenvolvimento.
     */
    WhatsAppView connect(EstablishmentId establishmentId, String phoneNumberId, String displayPhone);

    WhatsAppView disconnect(EstablishmentId establishmentId);
}
