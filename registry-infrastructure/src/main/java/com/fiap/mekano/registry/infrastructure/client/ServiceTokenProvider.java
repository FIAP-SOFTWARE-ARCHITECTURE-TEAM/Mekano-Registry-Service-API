package com.fiap.mekano.registry.infrastructure.client;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.rest.client.inject.RestClient;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * Obtém e guarda em cache o token {@code service:registry} (RN-046, RN-063). Sem segredo
 * configurado não há token; o token de quem chamou o Registry nunca é repassado.
 */
@ApplicationScoped
public class ServiceTokenProvider {

    private static final long MARGEM_SEGUNDOS = 30;

    private final AuthServiceRestClient authClient;
    private final String identificador;
    private final Optional<String> segredo;
    private final Clock relogio;

    private String token;
    private Instant validoAte = Instant.MIN;

    @Inject
    public ServiceTokenProvider(@RestClient AuthServiceRestClient authClient,
                                @ConfigProperty(name = "mekano.auth.service-id", defaultValue = "registry") String identificador,
                                @ConfigProperty(name = "mekano.auth.service-secret") Optional<String> segredo) {
        this(authClient, identificador, segredo, Clock.systemUTC());
    }

    ServiceTokenProvider(AuthServiceRestClient authClient, String identificador, Optional<String> segredo,
                         Clock relogio) {
        this.authClient = authClient;
        this.identificador = identificador;
        this.segredo = segredo.filter(s -> !s.isBlank());
        this.relogio = relogio;
    }

    public synchronized Optional<String> token() {
        if (segredo.isEmpty()) {
            return Optional.empty();
        }
        Instant agora = relogio.instant();
        if (token == null || !agora.isBefore(validoAte)) {
            var resposta = authClient.login(new AuthServiceRestClient.Credentials(identificador, segredo.get()));
            if (resposta == null || resposta.accessToken() == null || resposta.accessToken().isBlank()) {
                throw new IllegalStateException("Login de servico respondeu sem access_token");
            }
            token = resposta.accessToken();
            validoAte = agora.plusSeconds(resposta.expiresIn() - MARGEM_SEGUNDOS);
        }
        return Optional.of(token);
    }
}
