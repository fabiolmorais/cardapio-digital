package br.com.cardapio.application.port.in.delivery;

/** A retenção dos pinos (os 30 dias dos termos do Google): tira os vencidos, com a distância. */
public interface ForgetExpiredPinsUseCase {

    int forgetExpired();
}
