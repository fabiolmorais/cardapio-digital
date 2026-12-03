package br.com.cardapio.domain.shared.model;

import br.com.cardapio.domain.shared.exception.InvalidValueException;

/**
 * Telefone brasileiro com DDD, guardado só com dígitos (10 ou 11), sem o +55.
 */
public record PhoneNumber(String value) {

    public PhoneNumber {
        if (value == null) {
            throw new InvalidValueException("Informe o telefone");
        }
        value = value.replaceAll("\\D", "");
        if (value.length() > 11 && value.startsWith("55")) {
            value = value.substring(2);
        }
        if (!value.matches("[1-9]{2}\\d{8,9}")) {
            throw new InvalidValueException("Telefone inválido: use DDD + número");
        }
    }

    /**
     * O número como o WhatsApp manda (wa_id: "5511987654321"). Celulares cadastrados no WhatsApp antes
     * do nono dígito chegam sem ele ("551187654321"): o 9 volta, para ser o mesmo cliente que digitou o
     * número com 9 no cardápio. Fixos (começam de 2 a 5) ficam como vieram.
     */
    public static PhoneNumber fromWhatsApp(String waId) {
        PhoneNumber phone = new PhoneNumber(waId);
        String digits = phone.value();
        if (digits.length() == 10 && digits.charAt(2) >= '6') {
            return new PhoneNumber(digits.substring(0, 2) + "9" + digits.substring(2));
        }
        return phone;
    }

    /** Com o código do Brasil, só dígitos ("5511987654321"): como o WhatsApp e o wa.me esperam. */
    public String international() {
        return "55" + value;
    }
}
