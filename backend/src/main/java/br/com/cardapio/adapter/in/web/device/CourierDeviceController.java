package br.com.cardapio.adapter.in.web.device;

import br.com.cardapio.application.port.in.device.CurrentDevice;
import br.com.cardapio.application.port.in.device.ListCourierDevicesUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * A primeira tela do app do entregador (D3.1): os restaurantes a que este celular está vinculado.
 * Quem identifica cada vínculo é o cookie courier_&lt;id&gt;; vínculo desfeito tem o cookie apagado.
 */
@RestController
@RequestMapping("/api/v1/auth/courier-devices")
@Tag(name = "Aparelhos", description = "Vínculo de celulares, tablets e TVs ao restaurante")
class CourierDeviceController {

    private final ListCourierDevicesUseCase courierDevices;
    private final DeviceTokenCookie cookie;

    CourierDeviceController(ListCourierDevicesUseCase courierDevices, DeviceTokenCookie cookie) {
        this.courierDevices = courierDevices;
        this.cookie = cookie;
    }

    @GetMapping
    @Operation(operationId = "listCourierDevices",
            summary = "Os restaurantes em que este celular é aparelho de entregador (lista vazia se nenhum)")
    @ApiResponse(responseCode = "200", description = "Vínculos válidos, por nome do restaurante")
    ResponseEntity<List<CurrentDeviceResponse>> list(HttpServletRequest request) {
        Map<UUID, String> tokens = cookie.courierTokens(request);
        List<CurrentDevice> linked = courierDevices.list(tokens.values());
        Set<UUID> valid = linked.stream().map(d -> d.device().id().value()).collect(Collectors.toSet());
        ResponseEntity.BodyBuilder response = ResponseEntity.ok();
        tokens.keySet().stream()
                .filter(id -> !valid.contains(id))
                .forEach(id -> response.header(HttpHeaders.SET_COOKIE, cookie.clearCourier(id).toString()));
        return response.body(linked.stream().map(CurrentDeviceResponse::from).toList());
    }
}
