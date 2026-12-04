package br.com.cardapio.application.service.device;

import br.com.cardapio.application.port.in.device.CurrentDevice;
import br.com.cardapio.application.port.in.device.DeviceSummary;
import br.com.cardapio.domain.device.exception.InvalidDeviceException;
import br.com.cardapio.domain.device.model.DeviceId;
import br.com.cardapio.domain.device.model.DeviceType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class ListCourierDevicesServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-04T15:00:00Z");

    private static CurrentDevice device(DeviceType type, String establishment) {
        return new CurrentDevice(new DeviceSummary(DeviceId.newId(), "Celular", type, NOW, NOW), establishment);
    }

    @Test
    void keepsOnlyValidCourierLinksSortedByRestaurant() {
        Map<String, CurrentDevice> linked = Map.of(
                "sakura", device(DeviceType.COURIER, "Sakura Sushi"),
                "bistro", device(DeviceType.COURIER, "bistrô Aurora"),
                "garcom", device(DeviceType.WAITER, "Cantina"));
        var service = new ListCourierDevicesService(token -> {
            CurrentDevice found = linked.get(token);
            if (found == null) throw new InvalidDeviceException();
            return found;
        });

        List<CurrentDevice> result = service.list(List.of("sakura", "desvinculado", "garcom", "bistro"));

        assertThat(result).extracting(CurrentDevice::establishmentName).containsExactly("bistrô Aurora", "Sakura Sushi");
    }

    @Test
    void ignoresTokensBeyondTheLimit() {
        List<String> asked = new ArrayList<>();
        var service = new ListCourierDevicesService(token -> {
            asked.add(token);
            return device(DeviceType.COURIER, "Restaurante " + token);
        });

        service.list(IntStream.range(0, 30).mapToObj(String::valueOf).toList());

        assertThat(asked).hasSize(ListCourierDevicesService.MAX_TOKENS);
    }
}
