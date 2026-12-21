package com.fiap.mekano.registry.rest.security;

import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.Map;

/**
 * Gera, a cada execucao, um par Ed25519 efemero: a chave PUBLICA vai para a
 * configuracao do Registry ({@code mp.jwt.verify.publickey}) e a privada fica so
 * em memoria (propriedade de sistema do processo de teste) para {@link JwtTestTokens}
 * assinar tokens. Nenhuma chave e versionada.
 */
public class JwtKeyTestResource implements QuarkusTestResourceLifecycleManager {

    static final String PROP_PRIVATE_KEY = "mekano.test.jwt.private";

    @Override
    public Map<String, String> start() {
        try {
            KeyPair par = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
            System.setProperty(PROP_PRIVATE_KEY, Base64.getEncoder().encodeToString(par.getPrivate().getEncoded()));
            String pem = "-----BEGIN PUBLIC KEY-----\n"
                    + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(par.getPublic().getEncoded())
                    + "\n-----END PUBLIC KEY-----";
            return Map.of("mp.jwt.verify.publickey", pem);
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao gerar chave Ed25519 de teste", e);
        }
    }

    @Override
    public void stop() {
        System.clearProperty(PROP_PRIVATE_KEY);
    }
}
