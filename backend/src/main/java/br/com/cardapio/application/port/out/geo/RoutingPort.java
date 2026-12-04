package br.com.cardapio.application.port.out.geo;

import br.com.cardapio.domain.shared.model.GeoPoint;

import java.util.OptionalInt;

/**
 * O serviço de rotas (ADR 0016, seções 4 e 7): a distância pelas ruas, em metros, do restaurante até
 * o endereço. Vazio quando não há rota (uma ilha, um ponto no mar); {@code
 * GeoServiceUnavailableException} quando o serviço não responde.
 */
public interface RoutingPort {

    OptionalInt distanceMeters(GeoPoint from, GeoPoint to);
}
