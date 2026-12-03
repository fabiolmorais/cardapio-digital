package br.com.cardapio.application.port.in.delivery;

/** O pedido enviado: o token da página do pedido e o número para dizer no balcão. */
public record PlacedDeliveryOrder(String publicToken, int number) {
}
