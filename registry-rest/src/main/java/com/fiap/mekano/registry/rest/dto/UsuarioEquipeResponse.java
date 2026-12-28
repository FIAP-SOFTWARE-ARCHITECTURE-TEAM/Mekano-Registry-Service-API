package com.fiap.mekano.registry.rest.dto;

import org.eclipse.microprofile.openapi.annotations.media.Schema;

import java.util.UUID;

/** Nunca devolve a senha nem o hash (API_CONTRACTS 4.11). */
@Schema(description = "Usuario da equipe cadastrado")
public record UsuarioEquipeResponse(UUID uuid, String usuario, String nome, String perfil, Boolean isActive) {
}
