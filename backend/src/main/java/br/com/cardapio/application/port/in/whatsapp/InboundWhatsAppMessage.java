package br.com.cardapio.application.port.in.whatsapp;

import java.time.Instant;

/**
 * Uma mensagem que um cliente mandou ao WhatsApp do restaurante (aviso da Meta).
 *
 * @param phoneNumberId o número do restaurante na Meta (diz de qual restaurante é)
 * @param from          quem escreveu, como a Meta manda ("5511987654321")
 * @param profileName   o nome do perfil do WhatsApp de quem escreveu; pode faltar
 * @param text          o texto; null em foto, áudio e outros tipos
 */
public record InboundWhatsAppMessage(String phoneNumberId, String from, String profileName, String text,
                                     Instant sentAt) {
}
