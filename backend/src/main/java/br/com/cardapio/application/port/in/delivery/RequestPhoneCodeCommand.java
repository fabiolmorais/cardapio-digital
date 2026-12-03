package br.com.cardapio.application.port.in.delivery;

/** "Receber o código": o celular e o nome de quem vai pedir. */
public record RequestPhoneCodeCommand(String slug, String phone, String name) {
}
