package com.fiap.mekano.registry.rest.dto;

import java.util.UUID;

/** Identidade da equipe para o token; sem usuario e sem hash. */
public record VerificacaoEquipeResponse(UUID uuid, String nome, String perfil) {
}
