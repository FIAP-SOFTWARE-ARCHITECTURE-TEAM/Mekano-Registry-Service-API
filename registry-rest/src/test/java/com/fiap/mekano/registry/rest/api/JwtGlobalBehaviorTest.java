package com.fiap.mekano.registry.rest.api;

import com.fiap.mekano.registry.rest.security.JwtTestTokens;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;

/**
 * Comportamento GLOBAL do JWT (RN-046-4): a validacao do cabecalho Authorization
 * acontece em toda requisicao que o traz, nao so nos endpoints com perfil exigido.
 * Com a chave publica configurada, token invalido = 401 em qualquer rota (inclusive
 * as abertas); sem o cabecalho, as rotas abertas respondem normalmente e as de
 * negocio respondem 401.
 */
@QuarkusTest
class JwtGlobalBehaviorTest {

    private static final String CLIENTES = "/api/v4/clientes";

    @Test
    void getDeNegocioComBearerInvalidoRetorna401EmProblemJson() {
        for (String token : new String[]{
                "lixo.nao.jwt", JwtTestTokens.assinaturaForjada(), JwtTestTokens.expirado(),
                JwtTestTokens.emissorErrado(), JwtTestTokens.audienciaErrada()}) {
            given().auth().oauth2(token)
                    .when().get(CLIENTES)
                    .then().statusCode(401)
                    .contentType(containsString("application/problem+json"))
                    .body("status", is(401));
        }
    }

    @Test
    void getDeNegocioSemTokenRetorna401() {
        given().when().get(CLIENTES).then().statusCode(401);
    }

    @Test
    void rotaAbertaSemTokenRespondeNormalmente() {
        given().when().get("/q/health").then().statusCode(200);
        given().when().get("/q/openapi").then().statusCode(200);
    }

    @Test
    void rotaAbertaComBearerInvalidoTambemRetorna401PorqueAValidacaoEGlobal() {
        given().auth().oauth2("lixo.nao.jwt").when().get("/q/health").then().statusCode(401);
    }

    @Test
    void rotaAbertaComBearerValidoRespondeNormalmente() {
        given().auth().oauth2(JwtTestTokens.administrador()).when().get("/q/health").then().statusCode(200);
    }
}
