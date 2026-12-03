package br.com.cardapio.domain.whatsapp.exception;

import br.com.cardapio.domain.shared.exception.DomainException;

/** 422: o restaurante ainda não conectou o WhatsApp (não dá para confirmar o celular por ele). */
public class WhatsAppNotConnectedException extends DomainException {

    public WhatsAppNotConnectedException() {
        super("Este restaurante ainda não conectou o WhatsApp. Confirme o celular pelo código.");
    }
}
