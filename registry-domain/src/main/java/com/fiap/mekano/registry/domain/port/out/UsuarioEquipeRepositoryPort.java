package com.fiap.mekano.registry.domain.port.out;

import com.fiap.mekano.registry.domain.model.UsuarioEquipe;

import java.util.Optional;

/**
 * Porta de persistencia de usuarios da equipe. So o Registry acessa a tabela; a
 * funcao de login confere a senha pela rota interna (ADR-025).
 */
public interface UsuarioEquipeRepositoryPort {

    UsuarioEquipe create(UsuarioEquipe usuario, String criadoPor);

    boolean existsActiveByUsuario(String usuario);

    Optional<UsuarioEquipe> findActiveByUsuario(String usuario);
}
