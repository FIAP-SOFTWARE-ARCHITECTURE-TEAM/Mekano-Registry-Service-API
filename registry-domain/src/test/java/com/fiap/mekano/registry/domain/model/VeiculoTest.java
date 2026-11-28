package com.fiap.mekano.registry.domain.model;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class VeiculoTest {

    @Test
    void deveCriarVeiculoAtivoComPlacaNormalizada() {
        UUID clienteUuid = UUID.randomUUID();

        Veiculo veiculo = Veiculo.create(clienteUuid, "abc1d23", "Volkswagen", "Gol", 2020);

        assertThat(veiculo.getId()).isNotNull();
        assertThat(veiculo.getClienteUuid()).isEqualTo(clienteUuid);
        assertThat(veiculo.getPlaca().getValue()).isEqualTo("ABC1D23");
        assertThat(veiculo.getMarca()).isEqualTo("Volkswagen");
        assertThat(veiculo.getModelo()).isEqualTo("Gol");
        assertThat(veiculo.getAno()).isEqualTo(2020);
        assertThat(veiculo.getIsActive()).isTrue();
        assertThat(veiculo.getCreatedAt()).isNotNull();
    }

    @Test
    void deveReconstituirVeiculoInativo() {
        UUID id = UUID.randomUUID();
        UUID clienteUuid = UUID.randomUUID();

        Veiculo veiculo = Veiculo.reconstitute(
                id, clienteUuid, "ABC1234", "Fiat", "Uno", 2015,
                java.time.LocalDateTime.now(), Boolean.FALSE);

        assertThat(veiculo.getId()).isEqualTo(id);
        assertThat(veiculo.getClienteUuid()).isEqualTo(clienteUuid);
        assertThat(veiculo.getPlaca().getValue()).isEqualTo("ABC1234");
        assertThat(veiculo.getIsActive()).isFalse();
    }

    @Test
    void createDeveGerarIdsDistintos() {
        UUID clienteUuid = UUID.randomUUID();
        Veiculo v1 = Veiculo.create(clienteUuid, "ABC1D23", "VW", "Gol", 2020);
        Veiculo v2 = Veiculo.create(clienteUuid, "DEF4E56", "VW", "Polo", 2021);

        assertThat(v1.getId()).isNotEqualTo(v2.getId());
    }

    @Test
    void reconstituteDevePreservarDados() {
        UUID id = UUID.randomUUID();
        UUID clienteId = UUID.randomUUID();
        java.time.LocalDateTime createdAt = java.time.LocalDateTime.of(2026, 6, 26, 10, 30);

        Veiculo veiculo = Veiculo.reconstitute(id, clienteId, "ABC1D23", "Toyota", "Corolla", 2024, createdAt, true);

        assertThat(veiculo.getId()).isEqualTo(id);
        assertThat(veiculo.getClienteUuid()).isEqualTo(clienteId);
        assertThat(veiculo.getCreatedAt()).isEqualTo(createdAt);
        assertThat(veiculo.getPlaca().getValue()).isEqualTo("ABC1D23");
    }
}
