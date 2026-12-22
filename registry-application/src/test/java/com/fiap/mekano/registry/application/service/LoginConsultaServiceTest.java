package com.fiap.mekano.registry.application.service;

import com.fiap.mekano.registry.domain.exception.AppException;
import com.fiap.mekano.registry.domain.model.UsuarioEquipe;
import com.fiap.mekano.registry.domain.port.out.ClienteRepositoryPort;
import com.fiap.mekano.registry.domain.port.out.PasswordHasherPort;
import com.fiap.mekano.registry.domain.port.out.UsuarioEquipeRepositoryPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class LoginConsultaServiceTest {

    private final ClienteRepositoryPort clientes = mock(ClienteRepositoryPort.class);
    private final UsuarioEquipeRepositoryPort usuarios = mock(UsuarioEquipeRepositoryPort.class);
    private final PasswordHasherPort hasher = mock(PasswordHasherPort.class);
    private LoginConsultaService service;

    @BeforeEach
    void setUp() {
        when(hasher.hash(anyString())).thenReturn("hash-ficticio");
        service = new LoginConsultaService(clientes, usuarios, hasher);
    }

    @Test
    void usuarioInexistenteGastaOHashDummy() {
        when(usuarios.findActiveByUsuario("x")).thenReturn(Optional.empty());
        when(hasher.matches(any(), any())).thenReturn(true);

        assertThat(service.verificarEquipe(" x ", "s")).isEmpty();
        assertThat(service.verificarEquipe("x", "s")).isEmpty();
        verify(hasher, times(2)).matches("s", "hash-ficticio");
        verify(hasher, times(1)).hash(anyString());
    }

    @Test
    void senhaConfereSoComOHashDoUsuario() {
        UsuarioEquipe usuario = UsuarioEquipe.create("joao", "Joao", "hash", "mecanico");
        when(usuarios.findActiveByUsuario("joao")).thenReturn(Optional.of(usuario));
        when(hasher.matches("certa", "hash")).thenReturn(true);

        assertThat(service.verificarEquipe("joao", "certa")).contains(usuario);
        assertThat(service.verificarEquipe("joao", "errada")).isEmpty();
    }

    @Test
    void camposAusentesNaoConsultamNada() {
        assertThatThrownBy(() -> service.consultarCliente(" ")).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> service.consultarCliente(null)).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> service.verificarEquipe(null, "s")).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> service.verificarEquipe("u", "")).isInstanceOf(AppException.class);
        verifyNoInteractions(clientes, usuarios);
        verify(hasher, never()).matches(any(), any());
    }
}
