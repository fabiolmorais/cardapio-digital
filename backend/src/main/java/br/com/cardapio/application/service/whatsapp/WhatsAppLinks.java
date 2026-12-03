package br.com.cardapio.application.service.whatsapp;

import br.com.cardapio.domain.shared.model.PhoneNumber;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Os links wa.me: abrem a conversa com o número e, se houver, a mensagem pronta. */
public final class WhatsAppLinks {

    private WhatsAppLinks() {
    }

    public static String chat(PhoneNumber phone, String message) {
        String link = "https://wa.me/" + phone.international();
        return message == null ? link
                : link + "?text=" + URLEncoder.encode(message, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
