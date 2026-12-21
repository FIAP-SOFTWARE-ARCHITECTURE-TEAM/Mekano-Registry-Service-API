package com.fiap.mekano.registry.domain.port.out;

import com.fiap.mekano.registry.domain.model.UsuarioEquipe;

import java.util.Optional;

/**
 * Porta de persistencia de usuarios da equipe. O Registry e o unico que grava a
 * tabela; a funcao de login so a le, com credencial somente leitura.
 */
public interface UsuarioEquipeRepositoryPort {

    UsuarioEquipe create(UsuarioEquipe usuario, String criadoPor);

    boolean existsActiveByUsuario(String usuario);

    Optional<UsuarioEquipe> findActiveByUsuario(String usuario);
}
