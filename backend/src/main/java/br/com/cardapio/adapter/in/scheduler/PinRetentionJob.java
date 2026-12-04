package br.com.cardapio.adapter.in.scheduler;

import br.com.cardapio.application.port.in.delivery.ForgetExpiredPinsUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Uma vez por hora, tira os pinos dos endereços confirmados há mais de 30 dias, com a distância (ADR
 * 0016, seção 5: os termos do Google limitam a guarda das coordenadas). O endereço escrito fica, e o
 * próximo pedido pede para confirmar o pino de novo.
 *
 * Sem trava entre instâncias: é um UPDATE só, e a segunda instância não encontra mais nada.
 */
@Component
class PinRetentionJob {

    private static final Logger log = LoggerFactory.getLogger(PinRetentionJob.class);

    private final ForgetExpiredPinsUseCase forgetExpired;

    PinRetentionJob(ForgetExpiredPinsUseCase forgetExpired) {
        this.forgetExpired = forgetExpired;
    }

    @Scheduled(fixedDelayString = "${app.delivery.pin-retention-interval:PT1H}",
            initialDelayString = "${app.delivery.pin-retention-interval:PT1H}")
    void run() {
        int forgotten = forgetExpired.forgetExpired();
        if (forgotten > 0) {
            log.info("Pinos de endereço vencidos apagados: {}", forgotten);
        }
    }
}
