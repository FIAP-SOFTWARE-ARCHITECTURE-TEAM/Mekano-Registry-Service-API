package com.fiap.mekano.registry.application.service;

import com.fiap.mekano.registry.domain.exception.AppException;
import com.fiap.mekano.registry.domain.model.UsuarioEquipe;
import com.fiap.mekano.registry.domain.port.in.CreateUsuarioEquipeCommand;
import com.fiap.mekano.registry.domain.port.out.PasswordHasherPort;
import com.fiap.mekano.registry.domain.port.out.UsuarioEquipeRepositoryPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioEquipeServiceTest {

    private static final String HASH = "$2a$12$hash-de-teste";

    @Mock
    private UsuarioEquipeRepositoryPort usuarioRepository;

    @Mock
    private PasswordHasherPort passwordHasher;

    @InjectMocks
    private UsuarioEquipeService service;

    @Test
    void deveCadastrarGravandoSomenteOHashDaSenha() {
        when(usuarioRepository.existsActiveByUsuario("maria")).thenReturn(false);
        when(passwordHasher.hash("senha-secreta")).thenReturn(HASH);
        when(usuarioRepository.create(any(UsuarioEquipe.class), anyString()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UsuarioEquipe criado = service.execute(new CreateUsuarioEquipeCommand(
                " maria ", "Maria Souza", "senha-secreta", "recepcionista", "admin-uuid"));

        ArgumentCaptor<UsuarioEquipe> captor = ArgumentCaptor.forClass(UsuarioEquipe.class);
        verify(usuarioRepository).create(captor.capture(), org.mockito.ArgumentMatchers.eq("admin-uuid"));
        assertThat(captor.getValue().getSenhaHash()).isEqualTo(HASH).doesNotContain("senha-secreta");
        assertThat(criado.getUsuario()).isEqualTo("maria");
        assertThat(criado.getIsActive()).isTrue();
        assertThat(criado.toString()).doesNotContain("senha-secreta").doesNotContain(HASH);
    }

    @Test
    void deveRejeitarUsuarioJaAtivoCom409SemGravar() {
        when(usuarioRepository.existsActiveByUsuario("maria")).thenReturn(true);

        assertThatThrownBy(() -> service.execute(new CreateUsuarioEquipeCommand(
                "maria", "Outra Maria", "senha", "mecanico", "admin")))
                .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(409));

        verify(usuarioRepository, never()).create(any(UsuarioEquipe.class), anyString());
        verifyNoInteractions(passwordHasher);
    }

    @Test
    void deveRejeitarDadosInvalidosCom400SemConsultarNemGravar() {
        CreateUsuarioEquipeCommand semSenha = new CreateUsuarioEquipeCommand("maria", "Maria", null, "mecanico", "a");
        CreateUsuarioEquipeCommand perfilInvalido = new CreateUsuarioEquipeCommand("maria", "Maria", "s", "cliente", "a");
        CreateUsuarioEquipeCommand semUsuario = new CreateUsuarioEquipeCommand(" ", "Maria", "s", "mecanico", "a");
        CreateUsuarioEquipeCommand semNome = new CreateUsuarioEquipeCommand("maria", null, "s", "mecanico", "a");
        CreateUsuarioEquipeCommand senhaLonga = new CreateUsuarioEquipeCommand("maria", "Maria", "x".repeat(73), "mecanico", "a");

        for (CreateUsuarioEquipeCommand command : new CreateUsuarioEquipeCommand[]{
                semSenha, perfilInvalido, semUsuario, semNome, senhaLonga}) {
            assertThatThrownBy(() -> service.execute(command))
                    .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(400));
        }

        verifyNoInteractions(usuarioRepository, passwordHasher);
    }

    @Test
    void comandoNaoExpoeASenhaNoToString() {
        CreateUsuarioEquipeCommand command = new CreateUsuarioEquipeCommand(
                "maria", "Maria", "senha-secreta", "mecanico", "admin");

        assertThat(command.toString()).doesNotContain("senha-secreta").contains("maria");
    }
}
