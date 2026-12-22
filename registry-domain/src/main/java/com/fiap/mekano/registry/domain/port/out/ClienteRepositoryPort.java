package com.fiap.mekano.registry.domain.port.out;

import com.fiap.mekano.registry.domain.model.Cliente;
import com.fiap.mekano.registry.domain.model.ClienteLogin;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Porta de persistencia de Cliente.
 */
public interface ClienteRepositoryPort {

    Cliente create(Cliente cliente);

    Cliente update(Cliente cliente);

    Optional<Cliente> findById(UUID id);

    Optional<Cliente> findByCpf(String cpf);

    boolean existsByCpf(String cpf);

    /** Cadastro para o login (ADR-025): prefere o registro ativo; inclui o inativo. */
    Optional<ClienteLogin> findLoginByCpf(String cpf);

    /** CPF de outro cliente ativo (nao o proprio): base do 409 da correcao de CPF (ERR-050). */
    boolean existsActiveByCpfAndIdNot(String cpf, UUID id);

    /** Grava o novo CPF e a linha de auditoria (quem, quando, valor anterior) na mesma transacao (RN-034). */
    Cliente corrigirCpf(Cliente cliente, String valorAnterior, String corrigidoPor);

    List<Cliente> findAll(int page, int size, String sort, String nome, Boolean isActive);

    long countAll(String nome, Boolean isActive);

    void markAsDeleted(UUID id);

    void reactivate(UUID id);
}
