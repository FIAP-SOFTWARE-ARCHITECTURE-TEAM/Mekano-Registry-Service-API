package com.fiap.mekano.registry.application.service;

import com.fiap.mekano.registry.domain.exception.AppException;
import com.fiap.mekano.registry.domain.exception.Messages;
import com.fiap.mekano.registry.domain.model.UsuarioEquipe;
import com.fiap.mekano.registry.domain.port.in.CreateUsuarioEquipeCommand;
import com.fiap.mekano.registry.domain.port.in.UsuarioEquipeServicePort;
import com.fiap.mekano.registry.domain.port.out.PasswordHasherPort;
import com.fiap.mekano.registry.domain.port.out.UsuarioEquipeRepositoryPort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

/**
 * Cadastro de usuarios da equipe pelo administrador (RN-063, CR-008). A
 * autorizacao (so o administrador) e feita na borda REST; aqui ficam validacao,
 * unicidade e hash da senha.
 */
@ApplicationScoped
public class UsuarioEquipeService implements UsuarioEquipeServicePort {

    private final UsuarioEquipeRepositoryPort usuarioRepository;
    private final PasswordHasherPort passwordHasher;

    public UsuarioEquipeService(UsuarioEquipeRepositoryPort usuarioRepository, PasswordHasherPort passwordHasher) {
        this.usuarioRepository = usuarioRepository;
        this.passwordHasher = passwordHasher;
    }

    @Override
    @Transactional
    public UsuarioEquipe execute(CreateUsuarioEquipeCommand command) {
        // 400 (ERR-018) antes de consultar o banco e antes de gastar o hash.
        String usuario = UsuarioEquipe.validarCadastro(command.usuario(), command.nome(), command.perfil());
        String senha = UsuarioEquipe.validarSenha(command.senha());

        if (usuarioRepository.existsActiveByUsuario(usuario)) {
            throw new AppException(409, Messages.get("usuario.equipe.already.exists", usuario));
        }

        UsuarioEquipe novo = UsuarioEquipe.create(usuario, command.nome(), passwordHasher.hash(senha), command.perfil());
        return usuarioRepository.create(novo, command.criadoPor());
    }
}
