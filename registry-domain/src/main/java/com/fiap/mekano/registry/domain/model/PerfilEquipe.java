package com.fiap.mekano.registry.domain.model;

import java.util.Arrays;
import java.util.Optional;

/**
 * Perfis da equipe (SECURITY 2.1): valores de {@code groups} do token de equipe.
 * O perfil do cliente ({@code cliente}) nao existe aqui: perfil de equipe nunca
 * e gravado em {@code clientes} (RN-062).
 */
public enum PerfilEquipe {

    RECEPCIONISTA("recepcionista"),
    MECANICO("mecanico"),
    ALMOXARIFE("almoxarife"),
    ADMINISTRADOR("administrador");

    private final String valor;

    PerfilEquipe(String valor) {
        this.valor = valor;
    }

    public String getValor() {
        return valor;
    }

    /** Aceita somente o valor exato (minusculo), como no CHECK do banco. */
    public static Optional<PerfilEquipe> fromValor(String valor) {
        return Arrays.stream(values()).filter(p -> p.valor.equals(valor)).findFirst();
    }
}
