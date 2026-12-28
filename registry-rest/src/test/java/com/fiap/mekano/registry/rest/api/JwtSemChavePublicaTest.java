package com.fiap.mekano.registry.rest.api;

import com.fiap.mekano.registry.rest.security.JwtTestTokens;
import com.fiap.mekano.registry.rest.security.SemChavePublicaProfile;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;

/**
 * Subida sem REGISTRY_JWT_PUBLIC_KEY (RN-046-4): a aplicacao sobe, nenhum token e
 * aceito e SO as rotas protegidas respondem 401; health, metricas e OpenAPI seguem
 * disponiveis para a sonda do cluster.
 */
@QuarkusTest
@TestProfile(SemChavePublicaProfile.class)
class JwtSemChavePublicaTest {

    @Test
    void aplicacaoSobeEAsRotasAbertasRespondem() {
        given().when().get("/q/health").then().statusCode(200).body("status", is("UP"));
        given().when().get("/q/openapi").then().statusCode(200);
    }

    @Test
    void rotasProtegidasRespondem401SemTokenOuComQualquerToken() {
        given().when().get("/api/v4/clientes").then().statusCode(401);
        given().auth().oauth2("lixo.nao.jwt").when().get("/api/v4/clientes").then().statusCode(401);
        given().auth().oauth2(JwtTestTokens.assinaturaForjada()).when().get("/api/v4/clientes").then().statusCode(401);
        given().auth().oauth2(JwtTestTokens.assinaturaForjada()).contentType("application/json").body("{}")
                .when().post("/api/v4/usuarios-equipe").then().statusCode(401);
        given().auth().oauth2(JwtTestTokens.assinaturaForjada()).contentType("application/json")
                .body("{\"pecaUuids\":[]}")
                .when().post("/api/v4/internal/pecas/batch").then().statusCode(401);
    }
}
