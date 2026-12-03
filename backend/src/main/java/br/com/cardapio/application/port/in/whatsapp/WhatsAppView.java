package br.com.cardapio.application.port.in.whatsapp;

import java.time.Instant;

/**
 * O WhatsApp do restaurante na gestão (desenho "Gestão · Delivery e WhatsApp").
 *
 * @param displayPhone o número conectado, só dígitos com DDD; null sem conexão
 * @param replyText    o texto da resposta automática (o do restaurante ou o padrão)
 * @param customText   o restaurante escreveu o próprio texto
 * @param chatLink     o link para divulgar: abre o WhatsApp do restaurante com "Quero ver o cardápio";
 *                     null sem conexão
 */
public record WhatsAppView(boolean connected, String displayPhone, Instant connectedAt, boolean autoReply,
                           String replyText, boolean customText, String chatLink, String menuLink) {
}
