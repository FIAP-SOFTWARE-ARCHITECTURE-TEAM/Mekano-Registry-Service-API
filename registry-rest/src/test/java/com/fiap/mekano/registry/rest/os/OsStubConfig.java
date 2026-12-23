package com.fiap.mekano.registry.rest.os;

import io.quarkus.test.common.QuarkusTestResource;

/** Liga a OS e o login falsos a todos os @QuarkusTest do modulo. */
@QuarkusTestResource(OsStub.class)
public class OsStubConfig {
}
