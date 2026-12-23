package com.fiap.mekano.registry.domain.port.in;

import com.fiap.mekano.registry.domain.model.ClienteLogin;
import com.fiap.mekano.registry.domain.model.UsuarioEquipe;

import java.util.Optional;

/** Consultas internas para a funcao de login (RN-062, RN-063; CR-011, ADR-025). */
public interface LoginConsultaServicePort {

    /** Vazio quando o CPF nao tem cadastro; cliente inativo vem com {@code ativo = false}. */
    Optional<ClienteLogin> consultarCliente(String cpf);

    /** Vazio para usuario inexistente, inativo ou senha errada, sem distinguir. */
    Optional<UsuarioEquipe> verificarEquipe(String usuario, String senha);
}
