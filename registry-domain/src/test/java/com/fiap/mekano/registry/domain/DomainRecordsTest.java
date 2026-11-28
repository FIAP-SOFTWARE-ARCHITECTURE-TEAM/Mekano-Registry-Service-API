package com.fiap.mekano.registry.domain;

import com.fiap.mekano.registry.domain.model.Cliente;
import com.fiap.mekano.registry.domain.model.Peca;
import com.fiap.mekano.registry.domain.model.Servico;
import com.fiap.mekano.registry.domain.model.Veiculo;
import com.fiap.mekano.registry.domain.port.in.CreateClienteCommand;
import com.fiap.mekano.registry.domain.port.in.CreatePecaCommand;
import com.fiap.mekano.registry.domain.port.in.CreateServicoCommand;
import com.fiap.mekano.registry.domain.port.in.CreateVeiculoCommand;
import com.fiap.mekano.registry.domain.port.in.EnderecoCommand;
import com.fiap.mekano.registry.domain.port.in.UpdateClienteCommand;
import com.fiap.mekano.registry.domain.port.in.UpdatePecaCommand;
import com.fiap.mekano.registry.domain.port.in.UpdateServicoCommand;
import com.fiap.mekano.registry.domain.port.in.UpdateVeiculoCommand;
import com.fiap.mekano.registry.domain.valueobject.Endereco;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Domain Records - construtores e acessores")
class DomainRecordsTest {

    @Test
    @DisplayName("CreateClienteCommand deve expor campos")
    void createClienteCommand() {
        EnderecoCommand endereco = new EnderecoCommand("Rua A", "100", null, "Centro", "Sao Paulo", "SP", "01001000");
        CreateClienteCommand cmd = new CreateClienteCommand("Maria", "52998224725", "maria@teste.com", "11999999999", endereco);

        assertThat(cmd.nome()).isEqualTo("Maria");
        assertThat(cmd.cpf()).isEqualTo("52998224725");
        assertThat(cmd.endereco()).isEqualTo(endereco);
    }

    @Test
    @DisplayName("UpdateClienteCommand deve expor campos")
    void updateClienteCommand() {
        EnderecoCommand endereco = new EnderecoCommand("Rua B", "200", "Apto 1", "Bairro", "Campinas", "SP", "13000000");
        UpdateClienteCommand cmd = new UpdateClienteCommand("Joao", "joao@teste.com", "11988887777", endereco);

        assertThat(cmd.nome()).isEqualTo("Joao");
        assertThat(cmd.endereco().complemento()).isEqualTo("Apto 1");
    }

    @Test
    @DisplayName("CreateVeiculoCommand deve expor campos")
    void createVeiculoCommand() {
        UUID clienteUuid = UUID.randomUUID();
        CreateVeiculoCommand cmd = new CreateVeiculoCommand(clienteUuid, "ABC1D23", "VW", "Gol", 2020);

        assertThat(cmd.clienteUuid()).isEqualTo(clienteUuid);
        assertThat(cmd.placa()).isEqualTo("ABC1D23");
        assertThat(cmd.ano()).isEqualTo(2020);
    }

    @Test
    @DisplayName("UpdateVeiculoCommand deve expor campos opcionais")
    void updateVeiculoCommand() {
        UpdateVeiculoCommand cmd = new UpdateVeiculoCommand("Toyota", "Yaris", 2022);

        assertThat(cmd.marca()).isEqualTo("Toyota");
        assertThat(cmd.modelo()).isEqualTo("Yaris");
        assertThat(cmd.ano()).isEqualTo(2022);
    }

    @Test
    @DisplayName("CreatePecaCommand deve expor campos de catalogo")
    void createPecaCommand() {
        CreatePecaCommand cmd = new CreatePecaCommand("PEA-001", "Filtro", new BigDecimal("45.90"));

        assertThat(cmd.codigo()).isEqualTo("PEA-001");
        assertThat(cmd.valorUnitario()).isEqualByComparingTo("45.90");
    }

    @Test
    @DisplayName("UpdatePecaCommand deve expor campos de catalogo")
    void updatePecaCommand() {
        UpdatePecaCommand cmd = new UpdatePecaCommand("PEA-002", "Pastilha", new BigDecimal("120.00"));

        assertThat(cmd.codigo()).isEqualTo("PEA-002");
        assertThat(cmd.descricao()).isEqualTo("Pastilha");
    }

    @Test
    @DisplayName("CreateServicoCommand e UpdateServicoCommand devem expor campos")
    void servicoCommands() {
        CreateServicoCommand create = new CreateServicoCommand("Troca de oleo", "Desc", new BigDecimal("89.90"));
        UpdateServicoCommand update = new UpdateServicoCommand("Alinhamento", "Desc2", new BigDecimal("120.00"));

        assertThat(create.nome()).isEqualTo("Troca de oleo");
        assertThat(update.valorUnitario()).isEqualByComparingTo("120.00");
    }

    @Test
    @DisplayName("EnderecoCommand deve expor campos")
    void enderecoCommand() {
        EnderecoCommand cmd = new EnderecoCommand("Rua", "1", "Compl", "Bairro", "Cidade", "SP", "01001000");

        assertThat(cmd.logradouro()).isEqualTo("Rua");
        assertThat(cmd.complemento()).isEqualTo("Compl");
        assertThat(cmd.cep()).isEqualTo("01001000");
    }

    @Test
    @DisplayName("Entidades reconstituidas devem preservar identidade e estado")
    void entidadesReconstituidas() {
        UUID id = UUID.randomUUID();
        LocalDateTime createdAt = LocalDateTime.of(2026, 1, 1, 10, 0);
        Endereco endereco = new Endereco("Rua A", "100", null, "Centro", "Sao Paulo", "SP", "01001000");

        Cliente cliente = Cliente.reconstitute(id, "Maria", "52998224725", "maria@teste.com", "11999999999",
                endereco.getLogradouro(), endereco.getNumero(), endereco.getComplemento(), endereco.getBairro(),
                endereco.getCidade(), endereco.getUf(), endereco.getCep(),
                createdAt, true);
        Veiculo veiculo = Veiculo.reconstitute(id, id, "ABC1D23", "VW", "Gol", 2020, createdAt, true);
        Peca peca = Peca.reconstitute(id, "PEA-001", "Filtro", new BigDecimal("45.90"), createdAt, true);
        Servico servico = Servico.reconstitute(id, "Troca", "Desc", new BigDecimal("89.90"), createdAt, true);

        assertThat(cliente.getId()).isEqualTo(id);
        assertThat(cliente.getCreatedAt()).isEqualTo(createdAt);
        assertThat(veiculo.getPlaca().getValue()).isEqualTo("ABC1D23");
        assertThat(peca.getCodigo()).isEqualTo("PEA-001");
        assertThat(servico.getIsActive()).isTrue();
    }
}
