package br.com.cardapio.adapter.in.web.delivery;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * O cookie do celular identificado no delivery (ADR 0016, seção 3), com os cuidados do cookie da mesa:
 * HttpOnly, Secure, SameSite=Strict, e o caminho só da API do link deste restaurante
 * (/api/v1/public/delivery/{slug}): cada restaurante tem o seu, e um não vê o do outro.
 * O slug já foi conferido (só letras minúsculas, números e hífens) antes de chegar aqui.
 */
@Component
class DeliveryCustomerCookie {

    static final String NAME = "delivery_customer";

    private final boolean secure;
    private final Clock clock;

    DeliveryCustomerCookie(@Value("${app.security.refresh-token.cookie-secure:true}") boolean secure, Clock clock) {
        this.secure = secure;
        this.clock = clock;
    }

    ResponseCookie create(String slug, String value, Instant expiresAt) {
        return base(slug, value).maxAge(Duration.between(clock.instant(), expiresAt)).build();
    }

    ResponseCookie clear(String slug) {
        return base(slug, "").maxAge(Duration.ZERO).build();
    }

    private ResponseCookie.ResponseCookieBuilder base(String slug, String value) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Strict")
                .path(StorefrontController.PATH_PREFIX + slug);
    }
}
