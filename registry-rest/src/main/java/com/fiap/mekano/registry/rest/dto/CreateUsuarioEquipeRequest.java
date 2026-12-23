package com.fiap.mekano.registry.rest.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

/**
 * Request de cadastro de usuario da equipe (rota e campos PROPOSTOS, CR-008).
 * Sem Bean Validation: a validacao (400, ERR-018) e do dominio e roda depois da
 * checagem de perfil, para um nao administrador receber 403 e nao 400.
 */
@Getter
@Setter
@NoArgsConstructor
@Schema(description = "Cadastro de usuario da equipe (proposto)")
public class CreateUsuarioEquipeRequest {

    @Schema(required = true, example = "maria", maxLength = 50)
    private String usuario;

    @Schema(required = true, example = "Maria Souza", maxLength = 150)
    private String nome;

    @Schema(required = true, writeOnly = true, maxLength = 72,
            description = "Chega em claro so neste request (TLS); guardada somente como hash e nunca devolvida")
    private String senha;

    @Schema(required = true, example = "recepcionista",
            enumeration = {"recepcionista", "mecanico", "almoxarife", "administrador"})
    private String perfil;

    /** Nunca registra a senha. */
    @Override
    public String toString() {
        return "CreateUsuarioEquipeRequest[usuario=" + usuario + ", perfil=" + perfil + "]";
    }
}
