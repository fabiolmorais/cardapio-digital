package br.com.cardapio.adapter.in.web.device;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * O cookie com o token do aparelho. Mesmas proteções do refresh token (HttpOnly, Secure,
 * SameSite=Strict), mas vida longa: o aparelho fica vinculado até o gerente desvincular.
 * Path=/api/v1/auth: só vai para o login por PIN (Guia 6), não em toda chamada da API.
 *
 * <p>O celular do entregador (D3.1) pode estar vinculado a vários restaurantes: cada vínculo
 * guarda o token num cookie próprio, courier_&lt;id do aparelho&gt;, e a tela diz qual usar.
 */
@Component
public class DeviceTokenCookie {

    public static final String NAME = "device_token";
    static final String COURIER_PREFIX = "courier_";
    static final String PATH = "/api/v1/auth";
    /** O Chrome não aceita cookie com validade maior que 400 dias. */
    static final Duration MAX_AGE = Duration.ofDays(400);

    private final boolean secure;

    /** Mesma chave do refresh token: os dois cookies seguem a mesma regra de HTTPS. */
    DeviceTokenCookie(@Value("${app.security.refresh-token.cookie-secure:true}") boolean secure) {
        this.secure = secure;
    }

    ResponseCookie create(String value) {
        return build(NAME, value, MAX_AGE);
    }

    /** O vínculo de entregador: não toca no device_token (o celular pode ser também de garçom). */
    ResponseCookie createCourier(UUID deviceId, String value) {
        return build(COURIER_PREFIX + deviceId, value, MAX_AGE);
    }

    /** Apaga o cookie de um vínculo de entregador que não vale mais. */
    ResponseCookie clearCourier(UUID deviceId) {
        return build(COURIER_PREFIX + deviceId, "", Duration.ZERO);
    }

    /**
     * O token que identifica o aparelho: o do vínculo de entregador escolhido, se a tela mandou
     * um; senão, o device_token. Vazio se o cookie não existir (o serviço responde 401).
     */
    public String token(HttpServletRequest request, UUID courierDeviceId) {
        String name = courierDeviceId == null ? NAME : COURIER_PREFIX + courierDeviceId;
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (cookie.getName().equals(name)) {
                    return cookie.getValue();
                }
            }
        }
        return null;
    }

    /** Os vínculos de entregador guardados neste celular: id do aparelho → token. */
    Map<UUID, String> courierTokens(HttpServletRequest request) {
        Map<UUID, String> tokens = new LinkedHashMap<>();
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (cookie.getName().startsWith(COURIER_PREFIX)) {
                    try {
                        tokens.put(UUID.fromString(cookie.getName().substring(COURIER_PREFIX.length())),
                                cookie.getValue());
                    } catch (IllegalArgumentException e) {
                        // Nome que não é de um vínculo nosso: ignora.
                    }
                }
            }
        }
        return tokens;
    }

    private ResponseCookie build(String name, String value, Duration maxAge) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Strict")
                .path(PATH)
                .maxAge(maxAge)
                .build();
    }
}
