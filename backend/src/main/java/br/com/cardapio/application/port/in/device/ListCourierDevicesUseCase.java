package br.com.cardapio.application.port.in.device;

import java.util.Collection;
import java.util.List;

/**
 * Os restaurantes em que este celular é aparelho de entregador (D3.1). O entregador pode trabalhar
 * para vários restaurantes no mesmo celular: cada vínculo tem o seu token, num cookie próprio.
 */
public interface ListCourierDevicesUseCase {

    /**
     * Os vínculos ainda válidos entre os tokens dados, na ordem do nome do restaurante. Token
     * desconhecido, desvinculado ou de aparelho que não é de entregador fica de fora, sem erro.
     */
    List<CurrentDevice> list(Collection<String> deviceTokens);
}
