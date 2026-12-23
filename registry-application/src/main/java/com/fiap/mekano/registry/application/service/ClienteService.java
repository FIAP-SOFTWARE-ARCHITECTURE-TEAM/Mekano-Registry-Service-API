package com.fiap.mekano.registry.application.service;

import com.fiap.mekano.registry.domain.exception.AppException;
import com.fiap.mekano.registry.domain.exception.Messages;
import com.fiap.mekano.registry.domain.model.Cliente;
import com.fiap.mekano.registry.domain.port.in.ClienteServicePort;
import com.fiap.mekano.registry.domain.port.in.CorrigirDocumentoCommand;
import com.fiap.mekano.registry.domain.port.in.CreateClienteCommand;
import com.fiap.mekano.registry.domain.port.in.EnderecoCommand;
import com.fiap.mekano.registry.domain.port.in.UpdateClienteCommand;
import com.fiap.mekano.registry.domain.port.out.ClienteRepositoryPort;
import com.fiap.mekano.registry.domain.port.out.OrdemServicoQueryPort;
import com.fiap.mekano.registry.domain.port.out.VeiculoRepositoryPort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Casos de uso de Cliente.
 */
@ApplicationScoped
public class ClienteService implements ClienteServicePort {

    private final ClienteRepositoryPort clienteRepository;
    private final VeiculoRepositoryPort veiculoRepository;

    private final OrdemServicoQueryPort ordemServicoQuery;

    public ClienteService(ClienteRepositoryPort clienteRepository, VeiculoRepositoryPort veiculoRepository,
                          OrdemServicoQueryPort ordemServicoQuery) {
        this.ordemServicoQuery = ordemServicoQuery;
        this.clienteRepository = clienteRepository;
        this.veiculoRepository = veiculoRepository;
    }

    @Override
    @Transactional
    public Cliente execute(CreateClienteCommand command) {
        // A validacao dos digitos verificadores (ERR-006, 400) acontece no value object
        // Cpf, ao criar o cliente; a unicidade entre ativos devolve 409 (ERR-050).
        Cliente cliente = novoCliente(command);

        if (clienteRepository.existsByCpf(cliente.getCpf().getValue())) {
            throw new AppException(409, Messages.get("cliente.already.exists", cliente.getCpf().getValue()));
        }

        return clienteRepository.create(cliente);
    }

    private static Cliente novoCliente(CreateClienteCommand command) {
        EnderecoCommand endereco = command.endereco();
        return Cliente.create(
                command.nome(),
                command.cpf(),
                command.email(),
                command.telefone(),
                endereco == null ? null : endereco.logradouro(),
                endereco == null ? null : endereco.numero(),
                endereco == null ? null : endereco.complemento(),
                endereco == null ? null : endereco.bairro(),
                endereco == null ? null : endereco.cidade(),
                endereco == null ? null : endereco.uf(),
                endereco == null ? null : endereco.cep());
    }

    @Override
    @Transactional
    public Cliente update(UUID id, UpdateClienteCommand command) {
        Cliente cliente = clienteRepository.findById(id)
                .orElseThrow(() -> new AppException(404, Messages.get("cliente.not.found", id)));

        EnderecoCommand endereco = command.endereco();
        cliente.atualizar(
                command.nome(),
                command.email(),
                command.telefone(),
                endereco == null ? null : endereco.logradouro(),
                endereco == null ? null : endereco.numero(),
                endereco == null ? null : endereco.complemento(),
                endereco == null ? null : endereco.bairro(),
                endereco == null ? null : endereco.cidade(),
                endereco == null ? null : endereco.uf(),
                endereco == null ? null : endereco.cep());

        return clienteRepository.update(cliente);
    }

    @Override
    @Transactional
    public Cliente corrigirDocumento(UUID id, CorrigirDocumentoCommand command) {
        if (command == null || command.valorNovo() == null || command.valorNovo().isBlank()) {
            throw new AppException(400, Messages.get("cliente.documento.required"));
        }
        Cliente cliente = clienteRepository.findById(id)
                .orElseThrow(() -> new AppException(404, Messages.get("cliente.not.found", id)));

        String valorAnterior = cliente.getCpf().getValue();
        cliente.corrigirCpf(command.valorNovo());
        String valorNovo = cliente.getCpf().getValue();

        if (valorNovo.equals(valorAnterior)) {
            return cliente;
        }
        if (clienteRepository.existsActiveByCpfAndIdNot(valorNovo, id)) {
            throw new AppException(409, Messages.get("cliente.already.exists", valorNovo));
        }

        return clienteRepository.corrigirCpf(cliente, valorAnterior, command.corrigidoPor());
    }

    @Override
    public Cliente findById(UUID id) {
        return clienteRepository.findById(id)
                .orElseThrow(() -> new AppException(404, Messages.get("cliente.not.found", id)));
    }

    @Override
    public List<Cliente> findAll(int page, int size, String sort, String nome, Boolean isActive) {
        return clienteRepository.findAll(page, size, sort, nome, isActive);
    }

    @Override
    public long countAll(String nome, Boolean isActive) {
        return clienteRepository.countAll(nome, isActive);
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        // RN-031: consulta antes de qualquer acesso ao banco, para nao segurar conexao durante a chamada.
        if (ordemServicoQuery.existeNaoEncerradaDoCliente(id)) {
            throw new AppException(409, Messages.get("cliente.delete.os.nao.encerrada", id));
        }
        clienteRepository.markAsDeleted(id);
        // RN-032: inativar o cliente inativa seus veiculos na mesma transacao.
        veiculoRepository.markAllAsDeletedByCliente(id);
    }

    @Override
    @Transactional
    public void reactivate(UUID id) {
        Cliente cliente = clienteRepository.findById(id)
                .orElseThrow(() -> new AppException(404, Messages.get("cliente.not.found", id)));

        if (Boolean.FALSE.equals(cliente.getIsActive())
                && clienteRepository.existsByCpf(cliente.getCpf().getValue())) {
            throw new AppException(409, Messages.get("cliente.already.exists", cliente.getCpf().getValue()));
        }

        clienteRepository.reactivate(id);
    }
}
