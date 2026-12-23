package com.fiap.mekano.registry.domain.model;

import java.util.UUID;

/** Dados do cliente que a funcao de login precisa (ADR-025): nada de CPF, contato ou endereco. */
public record ClienteLogin(UUID uuid, String nome, boolean ativo, String perfil) {
}
