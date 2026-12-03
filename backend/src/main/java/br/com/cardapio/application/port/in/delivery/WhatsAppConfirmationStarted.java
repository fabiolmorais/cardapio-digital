package br.com.cardapio.application.port.in.delivery;

import java.time.Instant;

/**
 * "Confirmar pelo WhatsApp" começou: a tela abre a conversa com a mensagem pronta e espera.
 *
 * @param pollToken o segredo desta tela, para perguntar se a mensagem chegou (só ela abre a sessão)
 * @param message   a mensagem pronta, com o código
 * @param chatLink  o link wa.me que abre a conversa com o restaurante e a mensagem
 */
public record WhatsAppConfirmationStarted(String pollToken, String message, String chatLink, Instant expiresAt) {
}
