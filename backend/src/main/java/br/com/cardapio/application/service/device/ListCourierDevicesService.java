package br.com.cardapio.application.service.device;

import br.com.cardapio.application.port.in.device.CurrentDevice;
import br.com.cardapio.application.port.in.device.CurrentDeviceUseCase;
import br.com.cardapio.application.port.in.device.ListCourierDevicesUseCase;
import br.com.cardapio.domain.device.exception.InvalidDeviceException;
import br.com.cardapio.domain.device.model.DeviceType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * Sem transação própria de propósito: cada vínculo é de um restaurante, e o filtro por restaurante
 * do Hibernate vale para a transação inteira. Cada token passa pelo caso de uso do aparelho, numa
 * transação só dele.
 */
public class ListCourierDevicesService implements ListCourierDevicesUseCase {

    /** Um celular não tem motivo para guardar mais vínculos que isso; o resto é ignorado. */
    static final int MAX_TOKENS = 20;

    private final CurrentDeviceUseCase currentDevice;

    public ListCourierDevicesService(CurrentDeviceUseCase currentDevice) {
        this.currentDevice = currentDevice;
    }

    @Override
    public List<CurrentDevice> list(Collection<String> deviceTokens) {
        List<CurrentDevice> linked = new ArrayList<>();
        deviceTokens.stream().limit(MAX_TOKENS).forEach(token -> {
            try {
                CurrentDevice device = currentDevice.current(token);
                if (device.device().type() == DeviceType.COURIER) {
                    linked.add(device);
                }
            } catch (InvalidDeviceException e) {
                // Desvinculado: o celular apaga o cookie e o restaurante some da lista.
            }
        });
        linked.sort(Comparator.comparing(CurrentDevice::establishmentName, String.CASE_INSENSITIVE_ORDER));
        return linked;
    }
}
