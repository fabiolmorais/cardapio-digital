package br.com.cardapio.application.port.in.whatsapp;

import java.time.Instant;

/** O que chega pelo aviso da Meta (o webhook do WhatsApp). */
public interface ReceiveWhatsAppUseCase {

    /**
     * Um cliente escreveu: confirma o celular se a mensagem for a do "Confirmar pelo WhatsApp"; se não,
     * responde uma vez com o link do cardápio (a resposta automática). Número desconhecido: nada.
     */
    void received(InboundWhatsAppMessage message);

    /** Alguém da equipe respondeu pelo app WhatsApp Business: a resposta automática fica quieta. */
    void staffReplied(String phoneNumberId, String to, Instant sentAt);
}
