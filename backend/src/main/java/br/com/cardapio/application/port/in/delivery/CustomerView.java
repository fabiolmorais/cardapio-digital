package br.com.cardapio.application.port.in.delivery;

/**
 * O cliente identificado neste celular ("Olá, João").
 *
 * @param maskedPhone o telefone com só os 4 últimos números à mostra
 * @param known       já recebeu um pedido neste restaurante (vale para "pagar na retirada só quem já pediu")
 */
public record CustomerView(String name, String maskedPhone, boolean known) {
}
