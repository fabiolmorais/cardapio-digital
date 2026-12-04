package br.com.cardapio.domain.device.model;

/** Para que o aparelho serve no restaurante. */
public enum DeviceType {
    /** Celular do salão: chamados, pedidos e comandas. */
    WAITER,
    /** Tablet da cozinha ou do bar: fila de pedidos. */
    KITCHEN,
    /** TV do Modo TV: só mostra, ninguém entra com PIN nela. */
    TV,
    /**
     * O celular do próprio entregador (ADR 0016): um vínculo por restaurante, lado a lado no mesmo
     * celular, e só entregadores entram com PIN nele.
     */
    COURIER
}
