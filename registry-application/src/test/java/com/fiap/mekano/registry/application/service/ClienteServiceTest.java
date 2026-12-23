package com.fiap.mekano.registry.application.service;

import com.fiap.mekano.registry.domain.exception.AppException;
import com.fiap.mekano.registry.domain.model.Cliente;
import com.fiap.mekano.registry.domain.port.in.CorrigirDocumentoCommand;
import com.fiap.mekano.registry.domain.port.in.CreateClienteCommand;
import com.fiap.mekano.registry.domain.port.in.EnderecoCommand;
import com.fiap.mekano.registry.domain.port.in.UpdateClienteCommand;
import com.fiap.mekano.registry.domain.port.out.ClienteRepositoryPort;
import com.fiap.mekano.registry.domain.port.out.VeiculoRepositoryPort;
import com.fiap.mekano.registry.domain.port.out.OrdemServicoQueryPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClienteServiceTest {

    private static final String CPF = "52998224725";
    private static final EnderecoCommand ENDERECO =
            new EnderecoCommand("Rua A", "10", null, "Centro", "Sao Paulo", "SP", "01001000");

    @Mock
    private ClienteRepositoryPort clienteRepository;

    @Mock
    private VeiculoRepositoryPort veiculoRepository;

    @Mock
    OrdemServicoQueryPort ordemServicoQuery;

    @InjectMocks
    private ClienteService clienteService;

    @Test
    void deveCriarClienteQuandoCpfNaoExiste() {
        when(clienteRepository.existsByCpf(CPF)).thenReturn(false);
        when(clienteRepository.create(any(Cliente.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Cliente criado = clienteService.execute(
                new CreateClienteCommand("Maria", CPF, "maria@example.com", "11999999999", ENDERECO));

        assertThat(criado.getNome()).isEqualTo("Maria");
        assertThat(criado.getCpf().getValue()).isEqualTo(CPF);
        assertThat(criado.getIsActive()).isTrue();
        verify(clienteRepository).create(any(Cliente.class));
    }

    @Test
    void deveRejeitarCriacaoComCpfJaCadastrado() {
        when(clienteRepository.existsByCpf(CPF)).thenReturn(true);

        assertThatThrownBy(() -> clienteService.execute(
                new CreateClienteCommand("Maria", CPF, "maria@example.com", "11999999999", ENDERECO)))
                .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(409));

        verify(clienteRepository, never()).create(any(Cliente.class));
    }

    @Test
    void deveAtualizarClienteExistente() {
        Cliente existente = novoCliente("Maria");
        when(clienteRepository.findById(existente.getId())).thenReturn(Optional.of(existente));
        when(clienteRepository.update(any(Cliente.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Cliente atualizado = clienteService.update(existente.getId(), new UpdateClienteCommand(
                "Joao", "joao@example.com", "11988887777",
                new EnderecoCommand("Rua B", "20", null, "Centro", "Campinas", "SP", "13010000")));

        assertThat(atualizado.getNome()).isEqualTo("Joao");
        assertThat(atualizado.getEmail().getValue()).isEqualTo("joao@example.com");
        assertThat(atualizado.getCpf().getValue()).isEqualTo(CPF);
    }

    @Test
    void deveRetornar404AoAtualizarClienteInexistente() {
        UUID id = UUID.randomUUID();
        when(clienteRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> clienteService.update(id, new UpdateClienteCommand(
                "Joao", "joao@example.com", null, ENDERECO)))
                .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(404));
    }

    @Test
    void deveAtualizarClienteInativoSemTratarComoInexistente() {
        Cliente inativo = Cliente.reconstitute(
                UUID.randomUUID(), "Maria", CPF, "maria@example.com", null,
                "Rua A", "10", null, "Centro", "Sao Paulo", "SP", "01001000",
                java.time.LocalDateTime.now(), Boolean.FALSE);
        when(clienteRepository.findById(inativo.getId())).thenReturn(Optional.of(inativo));
        when(clienteRepository.update(any(Cliente.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Cliente atualizado = clienteService.update(inativo.getId(), new UpdateClienteCommand(
                "Joao", "joao@example.com", "11988887777", ENDERECO));

        assertThat(atualizado.getNome()).isEqualTo("Joao");
        verify(clienteRepository).update(any(Cliente.class));
    }

    @Test
    void deveRetornar404AoBuscarClienteInexistente() {
        UUID id = UUID.randomUUID();
        when(clienteRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> clienteService.findById(id))
                .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(404));
    }

    @Test
    void deveDelegarListagemEContagem() {
        when(clienteRepository.findAll(0, 20, "nome,asc", "Maria", true)).thenReturn(List.of());
        when(clienteRepository.countAll("Maria", true)).thenReturn(0L);

        assertThat(clienteService.findAll(0, 20, "nome,asc", "Maria", true)).isEmpty();
        assertThat(clienteService.countAll("Maria", true)).isZero();
    }

    @Test
    void deveDelegarSoftDeleteEReativacao() {
        Cliente inativo = Cliente.reconstitute(
                UUID.randomUUID(), "Maria", CPF, "maria@example.com", null,
                "Rua A", "10", null, "Centro", "Sao Paulo", "SP", "01001000",
                java.time.LocalDateTime.now(), Boolean.FALSE);
        when(clienteRepository.findById(inativo.getId())).thenReturn(Optional.of(inativo));
        when(clienteRepository.existsByCpf(CPF)).thenReturn(false);

        clienteService.delete(inativo.getId());
        clienteService.reactivate(inativo.getId());

        verify(clienteRepository).markAsDeleted(inativo.getId());
        verify(clienteRepository).reactivate(inativo.getId());
    }

    @Test
    void naoDeveReativarClienteQuandoCpfJaPertenceAOutroAtivo() {
        Cliente inativo = Cliente.reconstitute(
                UUID.randomUUID(), "Maria", CPF, "maria@example.com", null,
                "Rua A", "10", null, "Centro", "Sao Paulo", "SP", "01001000",
                java.time.LocalDateTime.now(), Boolean.FALSE);
        when(clienteRepository.findById(inativo.getId())).thenReturn(Optional.of(inativo));
        when(clienteRepository.existsByCpf(CPF)).thenReturn(true);

        assertThatThrownBy(() -> clienteService.reactivate(inativo.getId()))
                .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(409));

        verify(clienteRepository, never()).reactivate(inativo.getId());
    }


    @Test
    void deveRejeitarCadastroSemTelefoneOuForaDoFormatoSemConsultarOBanco() {
        for (String telefone : new String[]{null, "", "(11) 98765-4321", "5511987654321", "119999999"}) {
            assertThatThrownBy(() -> clienteService.execute(
                    new CreateClienteCommand("Maria", CPF, "maria@example.com", telefone, ENDERECO)))
                    .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(400));
        }
        verifyNoInteractions(clienteRepository);
    }

    @Test
    void deveRejeitarCpfComDigitosVerificadoresInvalidosCom400() {
        assertThatThrownBy(() -> clienteService.execute(
                new CreateClienteCommand("Maria", "12345678900", "maria@example.com", "11999999999", ENDERECO)))
                .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(400));
        verifyNoInteractions(clienteRepository);
    }

    @Test
    void deveInativarVeiculosEmCascataAoExcluirCliente() {
        UUID id = UUID.randomUUID();

        clienteService.delete(id);

        verify(clienteRepository).markAsDeleted(id);
        verify(veiculoRepository).markAllAsDeletedByCliente(id);
    }

    @Test
    void deveCorrigirCpfRegistrandoAuditoria() {
        Cliente existente = novoCliente("Maria");
        when(clienteRepository.findById(existente.getId())).thenReturn(Optional.of(existente));
        when(clienteRepository.existsActiveByCpfAndIdNot("11144477735", existente.getId())).thenReturn(false);
        when(clienteRepository.corrigirCpf(any(Cliente.class), anyString(), anyString()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Cliente corrigido = clienteService.corrigirDocumento(existente.getId(),
                new CorrigirDocumentoCommand("11144477735", "admin-uuid"));

        assertThat(corrigido.getCpf().getValue()).isEqualTo("11144477735");
        verify(clienteRepository).corrigirCpf(corrigido, CPF, "admin-uuid");
    }

    @Test
    void naoDeveCorrigirCpfInvalidoOuDeOutroClienteAtivo() {
        Cliente existente = novoCliente("Maria");
        when(clienteRepository.findById(existente.getId())).thenReturn(Optional.of(existente));

        assertThatThrownBy(() -> clienteService.corrigirDocumento(existente.getId(),
                new CorrigirDocumentoCommand("12345678900", "admin")))
                .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(400));

        when(clienteRepository.existsActiveByCpfAndIdNot("11144477735", existente.getId())).thenReturn(true);
        assertThatThrownBy(() -> clienteService.corrigirDocumento(existente.getId(),
                new CorrigirDocumentoCommand("11144477735", "admin")))
                .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(409));

        verify(clienteRepository, never()).corrigirCpf(any(Cliente.class), anyString(), anyString());
    }

    @Test
    void naoDeveCorrigirCpfSemValorOuDeClienteInexistente() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> clienteService.corrigirDocumento(id, new CorrigirDocumentoCommand("  ", "admin")))
                .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(400));
        assertThatThrownBy(() -> clienteService.corrigirDocumento(id, null))
                .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(400));

        when(clienteRepository.findById(id)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> clienteService.corrigirDocumento(id, new CorrigirDocumentoCommand("11144477735", "admin")))
                .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(404));
    }

    @Test
    void corrigirParaOMesmoCpfNaoGravaNemAudita() {
        Cliente existente = novoCliente("Maria");
        when(clienteRepository.findById(existente.getId())).thenReturn(Optional.of(existente));

        Cliente resultado = clienteService.corrigirDocumento(existente.getId(),
                new CorrigirDocumentoCommand(CPF, "admin"));

        assertThat(resultado.getCpf().getValue()).isEqualTo(CPF);
        verify(clienteRepository, never()).corrigirCpf(any(Cliente.class), anyString(), anyString());
    }

    private static Cliente novoCliente(String nome) {
        return Cliente.create(
                nome, CPF, "maria@example.com", "11999999999",
                "Rua A", "10", null, "Centro", "Sao Paulo", "SP", "01001000");
    }

    @Test
    void naoExcluiComOsNaoEncerrada() {
        UUID id = UUID.randomUUID();
        when(ordemServicoQuery.existeNaoEncerradaDoCliente(id)).thenReturn(true);

        assertThatThrownBy(() -> clienteService.delete(id))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("status", 409);
        verify(clienteRepository, never()).markAsDeleted(id);
        verify(veiculoRepository, never()).markAllAsDeletedByCliente(id);
    }

    @Test
    void naoExcluiQuandoOsNaoResponde() {
        UUID id = UUID.randomUUID();
        when(ordemServicoQuery.existeNaoEncerradaDoCliente(id)).thenThrow(new AppException(503, "indisponivel"));

        assertThatThrownBy(() -> clienteService.delete(id))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("status", 503);
        verify(clienteRepository, never()).markAsDeleted(id);
        verify(veiculoRepository, never()).markAllAsDeletedByCliente(id);
    }
}
