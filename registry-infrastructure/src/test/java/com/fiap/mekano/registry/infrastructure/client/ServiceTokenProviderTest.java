package com.fiap.mekano.registry.infrastructure.client;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class ServiceTokenProviderTest {

    private final AtomicInteger logins = new AtomicInteger();
    private Instant agora = Instant.parse("2026-12-23T12:00:00Z");

    private final Clock relogio = new Clock() {
        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return agora;
        }
    };

    private ServiceTokenProvider provider(Optional<String> segredo) {
        AuthServiceRestClient auth =
                c -> new AuthServiceRestClient.Token("t" + logins.incrementAndGet(), 900);
        return new ServiceTokenProvider(auth, "registry", segredo, relogio);
    }

    @Test
    void guardaOTokenAtePertoDeExpirar() {
        ServiceTokenProvider tokens = provider(Optional.of("s"));

        assertThat(tokens.token()).contains("t1");
        agora = agora.plusSeconds(869);
        assertThat(tokens.token()).contains("t1");
        agora = agora.plusSeconds(1);
        assertThat(tokens.token()).contains("t2");
    }

    @Test
    void semSegredoNaoHaLogin() {
        assertThat(provider(Optional.of(" ")).token()).isEmpty();
        assertThat(logins).hasValue(0);
    }
}
