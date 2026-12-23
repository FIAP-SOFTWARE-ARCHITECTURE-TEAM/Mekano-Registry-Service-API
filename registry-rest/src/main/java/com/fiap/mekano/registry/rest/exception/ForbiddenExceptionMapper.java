package com.fiap.mekano.registry.rest.exception;

import io.quarkus.security.ForbiddenException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/**
 * Token valido, mas o perfil do {@code groups} nao esta em {@code @RolesAllowed}
 * (RN-046): 403 em {@code application/problem+json}, no mesmo formato dos demais erros.
 */
@Provider
@ApplicationScoped
public class ForbiddenExceptionMapper implements ExceptionMapper<ForbiddenException> {

    @Context
    UriInfo uriInfo;

    @Override
    public Response toResponse(ForbiddenException exception) {
        String instance = uriInfo != null && uriInfo.getRequestUri() != null
                ? uriInfo.getRequestUri().toString()
                : null;
        return Response.status(403)
                .entity(ProblemDetail.of(403, "Perfil sem permissao para esta operacao", instance))
                .type("application/problem+json")
                .build();
    }
}
