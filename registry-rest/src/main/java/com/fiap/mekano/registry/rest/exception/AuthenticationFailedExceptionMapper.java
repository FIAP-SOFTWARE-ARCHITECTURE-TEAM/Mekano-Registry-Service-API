package com.fiap.mekano.registry.rest.exception;

import io.quarkus.security.AuthenticationFailedException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/**
 * Token presente mas invalido (assinatura, emissor, audiencia ou expiracao):
 * 401 em {@code application/problem+json} (ERR-070). Sem detalhe do motivo, para
 * nao orientar quem tenta forjar token.
 */
@Provider
@ApplicationScoped
public class AuthenticationFailedExceptionMapper implements ExceptionMapper<AuthenticationFailedException> {

    @Context
    UriInfo uriInfo;

    @Override
    public Response toResponse(AuthenticationFailedException exception) {
        String instance = uriInfo != null && uriInfo.getRequestUri() != null
                ? uriInfo.getRequestUri().toString()
                : null;
        return Response.status(401)
                .entity(ProblemDetail.of(401, "Token ausente ou invalido", instance))
                .type("application/problem+json")
                .build();
    }
}
