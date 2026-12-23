package com.fiap.mekano.registry.domain.valueobject;

import com.fiap.mekano.registry.domain.exception.AppException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** RN-061 (CR-004): somente digitos, 10 ou 11, com DDD e sem DDI. */
class TelefoneTest {

    @Test
    void deveAceitarCelularDeOnzeDigitos() {
        assertThat(new Telefone("11987654321").getValue()).isEqualTo("11987654321");
    }

    @Test
    void deveAceitarTelefoneFixoDeDezDigitos() {
        assertThat(new Telefone("1133334444").getValue()).isEqualTo("1133334444");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "119999999",        // 9 digitos
            "119876543210",     // 12 digitos
            "5511987654321",    // com DDI
            "(11) 98765-4321",  // com mascara
            "11 98765 4321",    // com espacos
            " 11987654321",     // espaco na ponta
            "1198765432a",      // com letra
            "20999999999",      // DDD inexistente
            "",                 // vazio
            "   "               // em branco
    })
    void deveRejeitarTelefoneForaDoFormato(String valor) {
        assertThatThrownBy(() -> new Telefone(valor))
                .isInstanceOfSatisfying(AppException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(400);
                    assertThat(ex.getMessage()).contains("10 ou 11 d").contains("sem DDI");
                });
    }

    @Test
    void deveRejeitarTelefoneNulo() {
        assertThatThrownBy(() -> new Telefone(null))
                .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(400));
    }
}
