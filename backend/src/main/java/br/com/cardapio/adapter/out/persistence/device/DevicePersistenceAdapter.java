package br.com.cardapio.adapter.out.persistence.device;

import br.com.cardapio.adapter.out.persistence.shared.EstablishmentFilter;
import br.com.cardapio.application.port.out.device.DevicePort;
import br.com.cardapio.application.port.out.device.LinkedDevice;
import br.com.cardapio.application.port.shared.PageQuery;
import br.com.cardapio.application.port.shared.ResultPage;
import br.com.cardapio.domain.account.model.EstablishmentId;
import br.com.cardapio.domain.device.model.Device;
import br.com.cardapio.domain.device.model.DeviceId;
import br.com.cardapio.domain.device.model.DeviceSecretHash;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Optional;

/**
 * Aparelhos de um restaurante, com a defesa em dobro do Guia 4 (WHERE + filtro). As exceções
 * são as buscas em que o próprio aparelho prova quem é (segredo do pedido ou token): nelas
 * ainda não se sabe o restaurante, é a busca que descobre.
 */
@Component
class DevicePersistenceAdapter implements DevicePort {

    private final DeviceJpaRepository devices;
    private final EstablishmentFilter establishmentFilter;

    DevicePersistenceAdapter(DeviceJpaRepository devices, EstablishmentFilter establishmentFilter) {
        this.devices = devices;
        this.establishmentFilter = establishmentFilter;
    }

    @Override
    public void save(Device device) {
        establishmentFilter.enable(device.establishmentId());
        devices.save(DevicePersistenceMapper.toEntity(device));
    }

    @Override
    public void markSeen(EstablishmentId establishmentId, DeviceId id, Instant at) {
        establishmentFilter.enable(establishmentId);
        devices.markSeen(establishmentId.value(), id.value(), at);
    }

    @Override
    public ResultPage<Device> findActive(EstablishmentId establishmentId, PageQuery page) {
        establishmentFilter.enable(establishmentId);
        Page<DeviceJpaEntity> rows = devices.findActive(establishmentId.value(),
                PageRequest.of(page.page(), page.size()));
        return new ResultPage<>(rows.map(DevicePersistenceMapper::toDomain).getContent(),
                page.page(), page.size(), rows.getTotalElements());
    }

    @Override
    public Optional<Device> find(EstablishmentId establishmentId, DeviceId id) {
        establishmentFilter.enable(establishmentId);
        return devices.findByIdAndEstablishmentId(id.value(), establishmentId.value())
                .map(DevicePersistenceMapper::toDomain);
    }

    @Override
    public Optional<LinkedDevice> findForClaim(DeviceId id) {
        return devices.findById(id.value()).flatMap(this::withEstablishmentName);
    }

    @Override
    public Optional<LinkedDevice> findActiveByTokenHash(DeviceSecretHash tokenHash) {
        return devices.findByTokenHashAndRevokedAtIsNull(tokenHash.value()).flatMap(this::withEstablishmentName);
    }

    private Optional<LinkedDevice> withEstablishmentName(DeviceJpaEntity entity) {
        Device device = DevicePersistenceMapper.toDomain(entity);
        return devices.findEstablishmentName(device.establishmentId().value())
                .map(name -> new LinkedDevice(device, name));
    }
}
