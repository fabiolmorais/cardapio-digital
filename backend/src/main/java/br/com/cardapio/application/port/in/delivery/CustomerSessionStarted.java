package br.com.cardapio.application.port.in.delivery;

import java.time.Instant;

/** O celular confirmado: o token vai no cookie (HttpOnly), e nunca no corpo da resposta. */
public record CustomerSessionStarted(String token, Instant expiresAt, CustomerView customer) {
}
