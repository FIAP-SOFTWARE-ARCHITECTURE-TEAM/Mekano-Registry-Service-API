package com.fiap.mekano.registry.infrastructure.repository;

import com.fiap.mekano.registry.domain.model.Cliente;
import com.fiap.mekano.registry.domain.port.out.ClienteRepositoryPort;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@TestTransaction
class ClienteRepositoryImplTest {

    private static final String CPF_MARIA = "52998224725";
    private static final String CPF_JOAO = "11144477735";
    private static final String CPF_ANA = "12345678909";

    @Inject
    ClienteRepositoryPort clienteRepository;

    @Inject
    ClienteCorrecaoDocumentoPanacheRepository correcaoRepository;

    @Test
    void deveCriarBuscarPorIdECpf() {
        Cliente salvo = clienteRepository.create(cliente("Maria", CPF_MARIA));

        assertThat(salvo.getId()).isNotNull();
        assertThat(clienteRepository.findById(salvo.getId()))
                .isPresent()
                .get()
                .satisfies(encontrado -> {
                    assertThat(encontrado.getNome()).isEqualTo("Maria");
                    assertThat(encontrado.getCpf().getValue()).isEqualTo(CPF_MARIA);
                    assertThat(encontrado.getIsActive()).isTrue();
                });
        assertThat(clienteRepository.findByCpf(CPF_MARIA)).isPresent();
        assertThat(clienteRepository.existsByCpf(CPF_MARIA)).isTrue();
    }

    @Test
    void deveFiltrarPorNomeEStatusComPaginacao() {
        clienteRepository.create(cliente("Maria Silva", CPF_MARIA));
        clienteRepository.create(cliente("Joao Souza", CPF_JOAO));
        Cliente ana = clienteRepository.create(cliente("Ana Maria", CPF_ANA));
        clienteRepository.markAsDeleted(ana.getId());

        List<Cliente> ativosComMaria = clienteRepository.findAll(0, 20, "nome,asc", "maria", true);
        assertThat(ativosComMaria)
                .extracting(Cliente::getNome)
                .containsExactly("Maria Silva");
        assertThat(clienteRepository.countAll("maria", true)).isEqualTo(1);

        List<Cliente> inativos = clienteRepository.findAll(0, 20, "nome,asc", null, false);
        assertThat(inativos)
                .extracting(Cliente::getNome)
                .containsExactly("Ana Maria");
        assertThat(clienteRepository.countAll(null, false)).isEqualTo(1);

        List<Cliente> primeiraPagina = clienteRepository.findAll(0, 2, "nome,asc", null, true);
        assertThat(primeiraPagina).hasSize(2);
        assertThat(clienteRepository.countAll(null, true)).isEqualTo(2);
    }

    @Test
    void deveAtualizarDadosDoCliente() {
        Cliente salvo = clienteRepository.create(cliente("Maria", CPF_MARIA));

        salvo.atualizar(
                "Maria Atualizada", "maria.nova@example.com", "11988887777",
                "Rua B", "20", "Apto 1", "Centro", "Campinas", "SP", "13010000");

        Cliente atualizado = clienteRepository.update(salvo);

        assertThat(atualizado.getNome()).isEqualTo("Maria Atualizada");
        assertThat(atualizado.getEmail().getValue()).isEqualTo("maria.nova@example.com");
        assertThat(atualizado.getCpf().getValue()).isEqualTo(CPF_MARIA);
        assertThat(atualizado.getEndereco().getCidade()).isEqualTo("Campinas");
    }

    @Test
    void deveExecutarSoftDeleteEReativacao() {
        Cliente salvo = clienteRepository.create(cliente("Maria", CPF_MARIA));

        clienteRepository.markAsDeleted(salvo.getId());

        assertThat(clienteRepository.existsByCpf(CPF_MARIA)).isFalse();
        assertThat(clienteRepository.findByCpf(CPF_MARIA)).isEmpty();
        assertThat(clienteRepository.findById(salvo.getId()))
                .get()
                .extracting(Cliente::getIsActive)
                .isEqualTo(false);

        clienteRepository.reactivate(salvo.getId());

        assertThat(clienteRepository.existsByCpf(CPF_MARIA)).isTrue();
        assertThat(clienteRepository.findById(salvo.getId()))
                .get()
                .extracting(Cliente::getIsActive)
                .isEqualTo(true);
    }

    @Test
    void devePermitirReutilizarCpfAposSoftDelete() {
        Cliente primeiro = clienteRepository.create(cliente("Maria", CPF_MARIA));
        clienteRepository.markAsDeleted(primeiro.getId());

        Cliente segundo = clienteRepository.create(cliente("Maria Nova", CPF_MARIA));

        assertThat(segundo.getId()).isNotEqualTo(primeiro.getId());
        assertThat(clienteRepository.findAll(0, 20, "nome,asc", null, true))
                .extracting(Cliente::getNome)
                .containsExactly("Maria Nova");
    }


    @Test
    void deveCorrigirCpfEAuditarSemAlterarOutrosDados() {
        Cliente salvo = clienteRepository.create(cliente("Maria", CPF_MARIA));
        salvo.corrigirCpf(CPF_JOAO);

        Cliente corrigido = clienteRepository.corrigirCpf(salvo, CPF_MARIA, "admin-uuid");

        assertThat(corrigido.getCpf().getValue()).isEqualTo(CPF_JOAO);
        assertThat(clienteRepository.findByCpf(CPF_JOAO)).isPresent();
        assertThat(clienteRepository.findByCpf(CPF_MARIA)).isEmpty();
        assertThat(correcaoRepository.count("clienteUuid = ?1 and valorAnterior = ?2 and valorNovo = ?3 and corrigidoPor = ?4",
                salvo.getId(), CPF_MARIA, CPF_JOAO, "admin-uuid")).isEqualTo(1);
    }

    @Test
    void existsActiveByCpfAndIdNotIgnoraOProprioClienteEInativos() {
        Cliente maria = clienteRepository.create(cliente("Maria", CPF_MARIA));
        Cliente joao = clienteRepository.create(cliente("Joao", CPF_JOAO));

        assertThat(clienteRepository.existsActiveByCpfAndIdNot(CPF_MARIA, maria.getId())).isFalse();
        assertThat(clienteRepository.existsActiveByCpfAndIdNot(CPF_MARIA, joao.getId())).isTrue();
        assertThat(clienteRepository.existsActiveByCpfAndIdNot(null, joao.getId())).isFalse();

        clienteRepository.markAsDeleted(maria.getId());
        assertThat(clienteRepository.existsActiveByCpfAndIdNot(CPF_MARIA, joao.getId())).isFalse();
    }

    @Test
    void findLoginByCpfPrefereOAtivoEInformaInativo() {
        Cliente antigo = clienteRepository.create(cliente("Antigo", CPF_MARIA));
        clienteRepository.markAsDeleted(antigo.getId());

        assertThat(clienteRepository.findLoginByCpf(CPF_MARIA)).get()
                .satisfies(login -> {
                    assertThat(login.ativo()).isFalse();
                    assertThat(login.perfil()).isEqualTo("cliente");
                });

        Cliente novo = clienteRepository.create(cliente("Novo", CPF_MARIA));

        assertThat(clienteRepository.findLoginByCpf(CPF_MARIA)).get()
                .satisfies(login -> {
                    assertThat(login.uuid()).isEqualTo(novo.getId());
                    assertThat(login.ativo()).isTrue();
                });
        assertThat(clienteRepository.findLoginByCpf(CPF_JOAO)).isEmpty();
        assertThat(clienteRepository.findLoginByCpf(" ")).isEmpty();
    }

    private static Cliente cliente(String nome, String cpf) {
        return Cliente.create(
                nome, cpf, "cliente@example.com", "11999999999",
                "Rua A", "10", null, "Centro", "Sao Paulo", "SP", "01001000");
    }
}
