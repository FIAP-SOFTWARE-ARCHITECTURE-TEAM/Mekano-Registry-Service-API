package com.fiap.mekano.registry.rest.security;

import com.fiap.mekano.registry.domain.exception.AppException;
import jakarta.ws.rs.core.SecurityContext;

/**
 * Verificacao de perfil na borda REST (SECURITY 2). O perfil vem do claim
 * {@code groups} do JWT validado com a chave publica compartilhada.
 *
 * <p>Esta onda aplica o JWT onde a spec exige perfil exclusivo e o Registry e o
 * dono: cadastro de usuarios da equipe e correcao de CPF (administrador). Os demais
 * endpoints usam {@code @RolesAllowed} conforme a matriz de SECURITY 2.2 (RN-046-4).
 */
public final class Perfis {

    public static final String ADMINISTRADOR = "administrador";

    private Perfis() {
    }

    /**
     * Exige token valido (401, ERR-070) e o perfil informado (403, mensagem do
     * erro especifico do endpoint). Devolve o identificador do ator (claim
     * {@code sub}) para a auditoria.
     */
    public static String exigir(SecurityContext context, String perfil, String mensagemSemPermissao) {
        if (context == null || context.getUserPrincipal() == null) {
            throw new AppException(401, "Token ausente ou invalido");
        }
        if (!context.isUserInRole(perfil)) {
            throw new AppException(403, mensagemSemPermissao);
        }
        return context.getUserPrincipal().getName();
    }
}
