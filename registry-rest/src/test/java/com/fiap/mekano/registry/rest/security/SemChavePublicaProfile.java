package com.fiap.mekano.registry.rest.security;

import io.quarkus.test.junit.QuarkusTestProfile;

import java.util.Map;

/**
 * Sobe o Registry como em um ambiente sem {@code REGISTRY_JWT_PUBLIC_KEY}: a chave
 * publica fica vazia (o valor padrao da configuracao) e nenhum token e aceito. Desliga o
 * recurso global que injeta a chave Ed25519 efemera, senao ele a reintroduziria.
 */
public class SemChavePublicaProfile implements QuarkusTestProfile {

    @Override
    public Map<String, String> getConfigOverrides() {
        return Map.of("mp.jwt.verify.publickey", "NONE");
    }

    @Override
    public boolean disableGlobalTestResources() {
        return true;
    }
}
