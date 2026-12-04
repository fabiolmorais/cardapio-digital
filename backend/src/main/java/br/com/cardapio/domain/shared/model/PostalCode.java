package br.com.cardapio.domain.shared.model;

import br.com.cardapio.domain.shared.exception.InvalidValueException;

/** O CEP, guardado só com os 8 números; aceita "01310-100" ou "01310100". */
public record PostalCode(String value) {

    public PostalCode {
        String digits = value == null ? "" : value.replaceAll("[\\s.-]", "");
        if (!digits.matches("\\d{8}") || digits.equals("00000000")) {
            throw new InvalidValueException("CEP inválido: são 8 números");
        }
        value = digits;
    }

    /** Como o cliente lê: "01310-100". */
    public String formatted() {
        return value.substring(0, 5) + "-" + value.substring(5);
    }
}
