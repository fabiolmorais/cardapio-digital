package br.com.cardapio.application.port.in.delivery;

import java.util.Optional;

/** O cliente do delivery se identifica pelo celular (ADR 0016, seção 3). */
public interface IdentifyCustomerUseCase {

    /** Manda o código de 6 números para o celular, em nome do restaurante. */
    void requestCode(RequestPhoneCodeCommand command);

    /** Confere o código: certo, o celular fica identificado por 90 dias. */
    CustomerSessionStarted confirmCode(ConfirmPhoneCodeCommand command);

    /** O link da resposta automática do WhatsApp: o celular fica identificado, sem código (uso único). */
    CustomerSessionStarted claimLink(String slug, String token);

    /** Quem está identificado neste celular; vazio sem sessão, com a sessão vencida ou de outro restaurante. */
    Optional<CustomerView> current(String slug, String sessionToken);

    /** "Não é você?": este celular deixa de estar identificado. */
    void forget(String slug, String sessionToken);
}
