package br.com.cardapio.application.port.in.delivery;

/** O cliente identificado envia o pedido de retirada (ADR 0016, seção 2). */
public interface PlaceDeliveryOrderUseCase {

    PlacedDeliveryOrder place(PlaceDeliveryOrderCommand command);
}
