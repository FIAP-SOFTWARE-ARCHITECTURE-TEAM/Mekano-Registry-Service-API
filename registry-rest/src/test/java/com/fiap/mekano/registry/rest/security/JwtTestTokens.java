package com.fiap.mekano.registry.rest.security;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Emite tokens no contrato do Mekano-Serverless (SECURITY 1.1): Ed25519, kid
 * {@code mekano-ed25519-01}, {@code iss} e {@code aud} {@code mekano-api}, {@code sub},
 * {@code name}, {@code groups}, {@code jti} e validade de 900 s.
 */
public final class JwtTestTokens {

    private JwtTestTokens() {
    }

    public static String administrador() {
        return token("0f4b8c1e-0000-4000-8000-000000000001", "Administrador", List.of("administrador"));
    }

    public static String comPerfil(String perfil) {
        return token("0f4b8c1e-0000-4000-8000-000000000002", "Fulano", List.of(perfil));
    }

    public static String token(String sub, String name, List<String> groups) {
        return montar("mekano-api", "mekano-api", sub, name, groups, Instant.now().plusSeconds(900), chaveDoRegistry());
    }

    public static String expirado() {
        return montar("mekano-api", "mekano-api", "sub", "n", List.of("administrador"),
                Instant.now().minusSeconds(60), chaveDoRegistry());
    }

    public static String emissorErrado() {
        return montar("outro-emissor", "mekano-api", "sub", "n", List.of("administrador"),
                Instant.now().plusSeconds(900), chaveDoRegistry());
    }

    public static String audienciaErrada() {
        return montar("mekano-api", "outra-api", "sub", "n", List.of("administrador"),
                Instant.now().plusSeconds(900), chaveDoRegistry());
    }

    /** Assinado por OUTRA chave: o Registry nao a conhece e deve recusar. */
    public static String assinaturaForjada() {
        try {
            KeyPair outra = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
            return montar("mekano-api", "mekano-api", "sub", "n", List.of("administrador"),
                    Instant.now().plusSeconds(900), outra.getPrivate());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static PrivateKey chaveDoRegistry() {
        try {
            byte[] der = Base64.getDecoder().decode(System.getProperty(JwtKeyTestResource.PROP_PRIVATE_KEY));
            return KeyFactory.getInstance("Ed25519").generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (Exception e) {
            throw new IllegalStateException("Chave privada de teste indisponivel", e);
        }
    }

    private static String montar(String iss, String aud, String sub, String name, List<String> groups,
                                 Instant exp, PrivateKey chave) {
        try {
            Instant agora = Instant.now();
            String header = "{\"alg\":\"EdDSA\",\"typ\":\"JWT\",\"kid\":\"mekano-ed25519-01\"}";
            String grupos = groups.stream().map(g -> "\"" + g + "\"").collect(Collectors.joining(","));
            String payload = "{\"iss\":\"" + iss + "\",\"aud\":\"" + aud + "\",\"sub\":\"" + sub + "\",\"name\":\""
                    + name + "\",\"groups\":[" + grupos + "],\"jti\":\"" + UUID.randomUUID() + "\",\"iat\":"
                    + agora.getEpochSecond() + ",\"nbf\":" + (agora.getEpochSecond() - 5) + ",\"exp\":"
                    + exp.getEpochSecond() + "}";
            String assinando = b64(header) + "." + b64(payload);
            Signature assinatura = Signature.getInstance("Ed25519");
            assinatura.initSign(chave);
            assinatura.update(assinando.getBytes(StandardCharsets.US_ASCII));
            return assinando + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(assinatura.sign());
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao assinar token de teste", e);
        }
    }

    private static String b64(String json) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }
}
