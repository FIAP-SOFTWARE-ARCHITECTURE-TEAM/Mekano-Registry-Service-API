package com.fiap.mekano.registry.rest.security;

import io.quarkus.test.common.QuarkusTestResource;

/** Liga a chave Ed25519 efemera a todos os @QuarkusTest do modulo. */
@QuarkusTestResource(JwtKeyTestResource.class)
public class JwtTestResourceConfig {
}
