package com.fiap.mekano.registry.domain.port.in;

import com.fiap.mekano.registry.domain.model.UsuarioEquipe;

/**
 * Casos de uso de usuarios da equipe. Troca de senha, edicao, inativacao e
 * listagem nao tem decisao (ARCHITECTURE 9.2 item 18) e nao existem.
 */
public interface UsuarioEquipeServicePort {

    UsuarioEquipe execute(CreateUsuarioEquipeCommand command);
}
