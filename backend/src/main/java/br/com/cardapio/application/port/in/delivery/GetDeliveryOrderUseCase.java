package br.com.cardapio.application.port.in.delivery;

/** A página pública do pedido: o token sozinho diz o pedido e o restaurante. */
public interface GetDeliveryOrderUseCase {

    DeliveryOrderView get(String publicToken);
}
