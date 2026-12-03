package br.com.cardapio.application.port.out.customer;

import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.customer.model.PhoneVerification;
import br.com.cardapio.domain.shared.model.PhoneNumber;

import java.time.Instant;
import java.util.Optional;

/** Os códigos para confirmar o celular do cliente do delivery. */
public interface PhoneVerificationPort {

    void insert(PhoneVerification verification);

    /** O código mais recente pedido para este celular, neste restaurante. */
    Optional<PhoneVerification> findLatest(EstablishmentId establishmentId, PhoneNumber phone);

    /** Quantos códigos foram pedidos para este celular depois do instante. */
    long countSince(EstablishmentId establishmentId, PhoneNumber phone, Instant since);

    /**
     * Grava as tentativas e a confirmação, só se ninguém confirmou antes (dois toques ao mesmo tempo
     * não usam o mesmo código duas vezes). false: já estava confirmado.
     */
    boolean saveIfUnconfirmed(PhoneVerification verification);
}
