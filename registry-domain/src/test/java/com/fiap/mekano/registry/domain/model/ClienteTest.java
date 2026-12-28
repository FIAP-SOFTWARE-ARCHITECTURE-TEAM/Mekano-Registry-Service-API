package com.fiap.mekano.registry.domain.model;

import com.fiap.mekano.registry.domain.exception.AppException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClienteTest {

    private static final String CPF_VALIDO = "52998224725";

    @Test
    void deveCriarClienteAtivoComDadosNormalizados() {
        Cliente cliente = Cliente.create(
                "  Maria Silva  ",
                CPF_VALIDO,
                " Maria@Example.com ",
                "11999999999",
                "Rua A",
                "10",
                null,
                "Centro",
                "Sao Paulo",
                "sp",
                "01001-000");

        assertThat(cliente.getId()).isNotNull();
        assertThat(cliente.getNome()).isEqualTo("Maria Silva");
        assertThat(cliente.getCpf().getValue()).isEqualTo(CPF_VALIDO);
        assertThat(cliente.getEmail().getValue()).isEqualTo("maria@example.com");
        assertThat(cliente.getTelefone().getValue()).isEqualTo("11999999999");
        assertThat(cliente.getEndereco().getUf()).isEqualTo("SP");
        assertThat(cliente.getEndereco().getCep()).isEqualTo("01001000");
        assertThat(cliente.getIsActive()).isTrue();
        assertThat(cliente.getCreatedAt()).isNotNull();
    }

    @Test
    void deveAtualizarDadosMantendoCpf() {
        Cliente cliente = Cliente.create(
                "Maria", CPF_VALIDO, "maria@example.com", "11999999999",
                "Rua A", "10", null, "Centro", "Sao Paulo", "SP", "01001000");

        cliente.atualizar(
                "Joao", "joao@example.com", "11988887777",
                "Rua B", "20", "Apto 1", "Bairro Novo", "Campinas", "SP", "13010000");

        assertThat(cliente.getNome()).isEqualTo("Joao");
        assertThat(cliente.getEmail().getValue()).isEqualTo("joao@example.com");
        assertThat(cliente.getTelefone().getValue()).isEqualTo("11988887777");
        assertThat(cliente.getEndereco().getLogradouro()).isEqualTo("Rua B");
        assertThat(cliente.getEndereco().getComplemento()).isEqualTo("Apto 1");
        assertThat(cliente.getCpf().getValue()).isEqualTo(CPF_VALIDO);
    }

    @Test
    void deveRejeitarNomeVazioNaCriacao() {
        assertThatThrownBy(() -> Cliente.create(
                "  ", CPF_VALIDO, "maria@example.com", null,
                "Rua A", "10", null, "Centro", "Sao Paulo", "SP", "01001000"))
                .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(400));
    }

    @Test
    void deveReconstituirClienteInativo() {
        Cliente cliente = Cliente.reconstitute(
                java.util.UUID.randomUUID(), "Maria", CPF_VALIDO, "maria@example.com", null,
                "Rua A", "10", null, "Centro", "Sao Paulo", "SP", "01001000",
                java.time.LocalDateTime.now(), Boolean.FALSE);

        assertThat(cliente.getIsActive()).isFalse();
    }

    @Test
    void deveRejeitarCpfInvalido() {
        assertThatThrownBy(() -> Cliente.create(
                "Maria", "00000000000", "maria@example.com", null,
                "Rua A", "10", null, "Centro", "Sao Paulo", "SP", "01001000"))
                .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(400));
    }

    @Test
    void deveRejeitarEmailInvalido() {
        assertThatThrownBy(() -> Cliente.create(
                "Maria", CPF_VALIDO, "email-invalido", null,
                "Rua A", "10", null, "Centro", "Sao Paulo", "SP", "01001000"))
                .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(400));
    }

    @Test
    void deveRejeitarTelefoneInvalido() {
        assertThatThrownBy(() -> Cliente.create(
                "Maria", CPF_VALIDO, "maria@example.com", "123",
                "Rua A", "10", null, "Centro", "Sao Paulo", "SP", "01001000"))
                .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(400));
    }

    @Test
    void deveRejeitarCadastroSemTelefone() {
        // RN-061: telefone obrigatorio (ERR-017)
        assertThatThrownBy(() -> Cliente.create(
                "Maria", CPF_VALIDO, "maria@example.com", "   ",
                "Rua A", "10", null, "Centro", "Sao Paulo", "SP", "01001000"))
                .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(400));
        assertThatThrownBy(() -> Cliente.create(
                "Maria", CPF_VALIDO, "maria@example.com", null,
                "Rua A", "10", null, "Centro", "Sao Paulo", "SP", "01001000"))
                .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(400));
    }

    @Test
    void deveRejeitarTelefoneComMascaraOuDdiNoCadastro() {
        assertThatThrownBy(() -> Cliente.create(
                "Maria", CPF_VALIDO, "maria@example.com", "(11) 98765-4321",
                "Rua A", "10", null, "Centro", "Sao Paulo", "SP", "01001000"))
                .isInstanceOf(AppException.class);
        assertThatThrownBy(() -> Cliente.create(
                "Maria", CPF_VALIDO, "maria@example.com", "5511987654321",
                "Rua A", "10", null, "Centro", "Sao Paulo", "SP", "01001000"))
                .isInstanceOf(AppException.class);
    }

    @Test
    void deveRejeitarRemoverTelefoneNaEdicao() {
        Cliente cliente = Cliente.create(
                "Maria", CPF_VALIDO, "maria@example.com", "11999999999",
                "Rua A", "10", null, "Centro", "Sao Paulo", "SP", "01001000");

        assertThatThrownBy(() -> cliente.atualizar(
                "Maria", "maria@example.com", null, "Rua A", "10", null, "Centro", "Sao Paulo", "SP", "01001000"))
                .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(400));
        assertThat(cliente.getTelefone().getValue()).isEqualTo("11999999999");
    }

    @Test
    void reconstituteToleraTelefoneAusenteDeRegistroLegado() {
        Cliente cliente = Cliente.reconstitute(
                java.util.UUID.randomUUID(), "Maria", CPF_VALIDO, "maria@example.com", null,
                "Rua A", "10", null, "Centro", "Sao Paulo", "SP", "01001000",
                java.time.LocalDateTime.now(), Boolean.TRUE);

        assertThat(cliente.getTelefone()).isNull();
    }

    @Test
    void corrigirCpfTrocaOCpfComValidacaoDosDigitos() {
        Cliente cliente = Cliente.create(
                "Maria", CPF_VALIDO, "maria@example.com", "11999999999",
                "Rua A", "10", null, "Centro", "Sao Paulo", "SP", "01001000");

        cliente.corrigirCpf("11144477735");
        assertThat(cliente.getCpf().getValue()).isEqualTo("11144477735");

        assertThatThrownBy(() -> cliente.corrigirCpf("12345678900"))
                .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(400));
        assertThat(cliente.getCpf().getValue()).isEqualTo("11144477735");
    }

    @Test
    void atualizarNaoAlteraOCpf() {
        Cliente cliente = Cliente.create(
                "Maria", CPF_VALIDO, "maria@example.com", "11999999999",
                "Rua A", "10", null, "Centro", "Sao Paulo", "SP", "01001000");
        cliente.atualizar("Maria", "maria@example.com", "1133334444", "Rua A", null, null, null, "Sao Paulo", "SP", "01001000");

        assertThat(cliente.getCpf().getValue()).isEqualTo(CPF_VALIDO);
        assertThat(cliente.getEndereco().getNumero()).isNull();
        assertThat(cliente.getEndereco().getBairro()).isNull();
    }

    @Test
    void reconstituteDevePreservarIdECreatedAt() {
        java.util.UUID id = java.util.UUID.fromString("550e8400-e29b-41d4-a716-446655440000");
        java.time.LocalDateTime createdAt = java.time.LocalDateTime.of(2026, 1, 15, 10, 30, 0);

        Cliente cliente = Cliente.reconstitute(id, "Maria", CPF_VALIDO, "maria@example.com", "11999999999",
                "Rua A", "10", null, "Centro", "Sao Paulo", "SP", "01001000", createdAt, true);

        assertThat(cliente.getId()).isEqualTo(id);
        assertThat(cliente.getCreatedAt()).isEqualTo(createdAt);
    }
}
