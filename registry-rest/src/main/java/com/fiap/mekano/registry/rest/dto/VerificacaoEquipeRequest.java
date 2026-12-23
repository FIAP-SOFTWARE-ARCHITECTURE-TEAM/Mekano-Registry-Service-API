package com.fiap.mekano.registry.rest.dto;

/** Credencial da equipe a conferir. */
public record VerificacaoEquipeRequest(String usuario, String senha) {

    @Override
    public String toString() {
        return "VerificacaoEquipeRequest[usuario=***, senha=***]";
    }
}
