package com.fiap.mekano.registry.rest.api;

import com.fiap.mekano.registry.rest.security.JwtTestTokens;
import io.quarkus.test.junit.QuarkusTest;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static io.restassured.RestAssured.given;

/**
 * Matriz de perfis do Registry (specs/SECURITY.md 2.2, RN-046-4): para cada endpoint,
 * os perfis permitidos nao recebem 401/403 e todos os demais recebem 403; sem token, 401.
 * O administrador aparece explicitamente (a heranca e resolvida nas anotacoes).
 */
@QuarkusTest
class AutorizacaoPorPerfilTest {

    private static final String U = "00000000-0000-0000-0000-000000000000";
    private static final List<String> PERFIS = List.of(
            "recepcionista", "mecanico", "almoxarife", "administrador", "cliente",
            "service:os", "service:billing", "service:supplies-purchase", "service:execution", "service:auth");

    private static final Set<String> CLI_ESCRITA = Set.of("recepcionista", "administrador");
    private static final Set<String> CLI_LEITURA = Set.of("recepcionista", "administrador", "service:os", "service:billing");
    private static final Set<String> SO_ADMIN = Set.of("administrador");
    private static final Set<String> PECA_ESCRITA = Set.of("almoxarife", "administrador");
    private static final Set<String> PECA_LEITURA = Set.of("recepcionista", "mecanico", "almoxarife", "administrador", "service:os");
    private static final Set<String> SERVICO_LEITURA = Set.of("recepcionista", "mecanico", "administrador", "service:os");
    private static final Set<String> BATCH = Set.of("service:supplies-purchase");

    private static final Set<String> LOGIN = Set.of("service:auth");

    private record Rota(String metodo, String caminho, Set<String> permitidos) {
    }

    private static List<Rota> rotas() {
        String c = "/api/v4/clientes";
        String v = "/api/v4/veiculos";
        String p = "/api/v4/pecas";
        String s = "/api/v4/servicos";
        return List.of(
                new Rota("POST", c, CLI_ESCRITA), new Rota("GET", c, CLI_LEITURA),
                new Rota("GET", c + "/" + U, CLI_LEITURA), new Rota("PUT", c + "/" + U, CLI_ESCRITA),
                new Rota("DELETE", c + "/" + U, SO_ADMIN), new Rota("PATCH", c + "/" + U + "/reativar", SO_ADMIN),
                new Rota("PATCH", c + "/" + U + "/documento", SO_ADMIN),
                new Rota("POST", v, CLI_ESCRITA), new Rota("GET", v, CLI_LEITURA),
                new Rota("GET", v + "/" + U, CLI_LEITURA), new Rota("PUT", v + "/" + U, CLI_ESCRITA),
                new Rota("DELETE", v + "/" + U, SO_ADMIN), new Rota("PATCH", v + "/" + U + "/reativar", SO_ADMIN),
                new Rota("POST", p, PECA_ESCRITA), new Rota("GET", p, PECA_LEITURA),
                new Rota("GET", p + "/" + U, PECA_LEITURA), new Rota("PUT", p + "/" + U, PECA_ESCRITA),
                new Rota("DELETE", p + "/" + U, PECA_ESCRITA), new Rota("PATCH", p + "/" + U + "/reativar", PECA_ESCRITA),
                new Rota("POST", s, SO_ADMIN), new Rota("GET", s, SERVICO_LEITURA),
                new Rota("GET", s + "/" + U, SERVICO_LEITURA), new Rota("PUT", s + "/" + U, SO_ADMIN),
                new Rota("DELETE", s + "/" + U, SO_ADMIN), new Rota("PATCH", s + "/" + U + "/reativar", SO_ADMIN),
                new Rota("POST", "/api/v4/internal/pecas/batch", BATCH),
                new Rota("POST", "/api/v4/internal/auth/clientes/consulta", LOGIN),
                new Rota("POST", "/api/v4/internal/auth/equipe/verificacao", LOGIN),
                new Rota("POST", "/api/v4/usuarios-equipe", SO_ADMIN));
    }

    private static int chamar(Rota rota, String token) {
        var requisicao = given().contentType("application/json").body("{}");
        if (token != null) {
            requisicao = requisicao.auth().oauth2(token);
        }
        return requisicao.when().request(rota.metodo(), rota.caminho()).then().extract().statusCode();
    }

    @Test
    void cadaEndpointSoAceitaOsPerfisDaMatriz() {
        SoftAssertions erros = new SoftAssertions();
        for (Rota rota : rotas()) {
            for (String perfil : PERFIS) {
                int status = chamar(rota, JwtTestTokens.comPerfil(perfil));
                String quem = rota.metodo() + " " + rota.caminho() + " como " + perfil;
                if (rota.permitidos().contains(perfil)) {
                    erros.assertThat(status).as(quem + " deve ser permitido").isNotIn(401, 403);
                } else {
                    erros.assertThat(status).as(quem + " deve ser negado").isEqualTo(403);
                }
            }
        }
        erros.assertAll();
    }

    @Test
    void semTokenTodoEndpointResponde401() {
        SoftAssertions erros = new SoftAssertions();
        for (Rota rota : rotas()) {
            erros.assertThat(chamar(rota, null)).as(rota.metodo() + " " + rota.caminho() + " sem token").isEqualTo(401);
        }
        erros.assertAll();
    }

    @Test
    void negacaoRetornaProblemJson() {
        given().auth().oauth2(JwtTestTokens.comPerfil("mecanico"))
                .when().get("/api/v4/clientes")
                .then().statusCode(403)
                .contentType(org.hamcrest.Matchers.containsString("application/problem+json"))
                .body("status", org.hamcrest.Matchers.is(403));
    }
}
