package com.fiap.mekano.registry.infrastructure.client;

import com.fiap.mekano.registry.domain.exception.AppException;
import com.fiap.mekano.registry.domain.exception.Messages;
import com.fiap.mekano.registry.domain.port.out.OrdemServicoQueryPort;
import io.quarkus.logging.Log;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.jboss.logging.MDC;

import java.util.UUID;

/**
 * RN-031: consulta a OS com o token do próprio Registry. Falha fechada: qualquer problema no
 * login ou na OS vira 503 e a exclusão não acontece.
 */
@ApplicationScoped
public class OrdemServicoRestAdapter implements OrdemServicoQueryPort {

    private final OrdemServicoRestClient client;
    private final ServiceTokenProvider tokens;

    public OrdemServicoRestAdapter(@RestClient OrdemServicoRestClient client, ServiceTokenProvider tokens) {
        this.client = client;
        this.tokens = tokens;
    }

    @Override
    public boolean existeNaoEncerradaDoCliente(UUID clienteUuid) {
        return consultar(clienteUuid, null);
    }

    @Override
    public boolean existeNaoEncerradaComPeca(UUID pecaUuid) {
        return consultar(null, pecaUuid);
    }

    private boolean consultar(UUID clienteUuid, UUID pecaUuid) {
        OrdemServicoRestClient.NaoEncerradas resposta;
        try {
            String token = tokens.token()
                    .orElseThrow(() -> new IllegalStateException("REGISTRY_SERVICE_SECRET nao configurado"));
            resposta = client.naoEncerradas("Bearer " + token, (String) MDC.get("correlationId"),
                    clienteUuid, pecaUuid);
        } catch (RuntimeException e) {
            Log.warnf(e, "Consulta de OS nao encerradas falhou; exclusao recusada");
            throw indisponivel(e);
        }
        if (resposta == null || resposta.existe() == null) {
            Log.warn("A OS respondeu sem o campo 'existe'; exclusao recusada");
            throw indisponivel(null);
        }
        return resposta.existe();
    }

    private static AppException indisponivel(Throwable causa) {
        return new AppException(503, Messages.get("os.indisponivel"), causa);
    }
}
