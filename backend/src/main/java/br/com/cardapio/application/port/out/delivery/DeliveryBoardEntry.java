package br.com.cardapio.application.port.out.delivery;

import br.com.cardapio.domain.delivery.model.DeliveryOrder;

import java.util.Objects;

/**
 * Um pedido no painel Delivery, com o que vem de outras tabelas: o número do pedido, o nome e o telefone
 * do cliente (a equipe do restaurante vê) e quantos pedidos ele já buscou aqui.
 *
 * @param customerPhone  o celular com DDD, só números; null se o cliente foi anonimizado
 * @param finishedOrders os pedidos dele já entregues ou retirados neste restaurante
 */
public record DeliveryBoardEntry(DeliveryOrder order, int number, String customerName, String customerPhone,
                                 long finishedOrders) {

    public DeliveryBoardEntry {
        Objects.requireNonNull(order);
        Objects.requireNonNull(customerName);
    }
}
