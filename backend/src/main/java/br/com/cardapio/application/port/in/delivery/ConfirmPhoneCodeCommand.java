package br.com.cardapio.application.port.in.delivery;

/** O código de 6 números que chegou no celular. */
public record ConfirmPhoneCodeCommand(String slug, String phone, String code) {
}
