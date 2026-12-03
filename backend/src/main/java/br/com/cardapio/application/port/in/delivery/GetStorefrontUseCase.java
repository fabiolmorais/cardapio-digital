package br.com.cardapio.application.port.in.delivery;

/** Abre o link do delivery do restaurante (público). */
public interface GetStorefrontUseCase {

    /** 404 se o slug não existe ou o restaurante não ligou o delivery. */
    Storefront get(String slug);
}
