package com.fiap.mekano.registry.infrastructure.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.QueryParam;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

import java.util.UUID;

/** Rota interna da OS (API_CONTRACTS 1.15). A URL base já inclui {@code /api/v1}. */
@Path("/internal/os")
@RegisterRestClient(configKey = "os-api")
public interface OrdemServicoRestClient {

    @GET
    @Path("/nao-encerradas")
    NaoEncerradas naoEncerradas(@HeaderParam("Authorization") String authorization,
                                @HeaderParam("X-Correlation-Id") String correlationId,
                                @QueryParam("clienteUuid") UUID clienteUuid,
                                @QueryParam("pecaUuid") UUID pecaUuid);

    @JsonIgnoreProperties(ignoreUnknown = true)
    record NaoEncerradas(Boolean existe, long total) {
    }
}
