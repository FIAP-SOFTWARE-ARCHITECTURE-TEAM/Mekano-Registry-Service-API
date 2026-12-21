package com.fiap.mekano.registry.infrastructure.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BcryptPasswordHasherTest {

    private final BcryptPasswordHasher hasher = new BcryptPasswordHasher();

    @Test
    void deveGerarHashBcryptComSalNaoReversivel() {
        String hash1 = hasher.hash("senha-secreta");
        String hash2 = hasher.hash("senha-secreta");

        assertThat(hash1).startsWith("$2a$12$").doesNotContain("senha-secreta");
        assertThat(hash1).isNotEqualTo(hash2); // sal aleatorio por hash
        assertThat(hasher.matches("senha-secreta", hash1)).isTrue();
        assertThat(hasher.matches("senha-secreta", hash2)).isTrue();
    }

    @Test
    void deveRecusarSenhaErradaOuAusente() {
        String hash = hasher.hash("senha-secreta");

        assertThat(hasher.matches("outra", hash)).isFalse();
        assertThat(hasher.matches(null, hash)).isFalse();
        assertThat(hasher.matches("senha-secreta", null)).isFalse();
    }
}
