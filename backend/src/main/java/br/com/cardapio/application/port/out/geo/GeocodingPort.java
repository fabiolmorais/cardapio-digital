package br.com.cardapio.application.port.out.geo;

import br.com.cardapio.domain.shared.model.GeoPoint;

import java.util.Optional;

/**
 * A geocodificação (ADR 0016, seção 5): o ponto aproximado de um endereço escrito, para o pino
 * começar perto; quem confirma o ponto é a pessoa, no mapa. Vazio quando não acha;
 * {@code GeoServiceUnavailableException} quando o serviço não responde.
 *
 * <p>O resultado não é guardado aqui: os termos do Google limitam a guarda das coordenadas.
 */
public interface GeocodingPort {

    Optional<GeoPoint> locate(String address);
}
