package br.com.cardapio.adapter.in.web.whatsapp;

import br.com.cardapio.adapter.in.web.shared.AuthenticatedUser;
import br.com.cardapio.application.port.in.whatsapp.ManageWhatsAppUseCase;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.Set;

/**
 * Conecta o número do WhatsApp à mão (app.whatsapp.manual-connect=true): o número de teste da Meta no
 * desenvolvimento e o número falso do e2e. Na publicação, quem conecta é o cadastro da Meta dentro da
 * gestão (Embedded Signup), que prova que o número é do restaurante; à mão, qualquer dono poderia pegar o
 * número de outro. Por isso só sobe com um banco local, como a caixa de saída. Fora da documentação.
 */
@RestController
@Hidden
@RequestMapping("/api/v1/dev/whatsapp/connection")
@PreAuthorize("hasRole('OWNER')")
@ConditionalOnProperty(prefix = "app.whatsapp", name = "manual-connect", havingValue = "true")
class ManualWhatsAppConnectionController {

    private static final Set<String> LOCAL_DATABASE_HOSTS = Set.of("localhost", "127.0.0.1", "postgres");

    private final ManageWhatsAppUseCase manage;

    ManualWhatsAppConnectionController(ManageWhatsAppUseCase manage, ObjectProvider<JdbcConnectionDetails> database) {
        JdbcConnectionDetails details = database.getIfAvailable();
        if (!isLocalDatabase(details == null ? null : details.getJdbcUrl())) {
            throw new IllegalStateException("app.whatsapp.manual-connect só vale com um banco local");
        }
        this.manage = manage;
    }

    @PutMapping
    WhatsAppResponse connect(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody WhatsAppRequests.Connect body) {
        return WhatsAppResponse.from(manage.connect(AuthenticatedUser.from(jwt).establishmentId(),
                body.phoneNumberId(), body.displayPhone()));
    }

    @DeleteMapping
    WhatsAppResponse disconnect(@AuthenticationPrincipal Jwt jwt) {
        return WhatsAppResponse.from(manage.disconnect(AuthenticatedUser.from(jwt).establishmentId()));
    }

    static boolean isLocalDatabase(String jdbcUrl) {
        if (jdbcUrl == null || !jdbcUrl.startsWith("jdbc:")) {
            return false;
        }
        String host = URI.create(jdbcUrl.substring("jdbc:".length())).getHost();
        return host != null && LOCAL_DATABASE_HOSTS.contains(host);
    }
}
