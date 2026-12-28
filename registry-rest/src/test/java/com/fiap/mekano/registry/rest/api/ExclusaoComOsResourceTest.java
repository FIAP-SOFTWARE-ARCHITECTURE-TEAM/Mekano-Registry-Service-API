package com.fiap.mekano.registry.rest.api;

import com.fiap.mekano.registry.rest.os.OsStub;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;

/** Criterios de aceite da RN-031 e a falha da OS ou do login (503, nada excluido). */
@QuarkusTest
class ExclusaoComOsResourceTest extends AbstractResourceTest {

    private static final String CLIENTES = "/api/v4/clientes";
    private static final String PECAS = "/api/v4/pecas";
    private static final String OS_ABERTA = "{\"existe\":true,\"total\":1}";

    @BeforeEach
    @AfterEach
    void reiniciarStub() {
        OsStub.reiniciar();
    }

    @Test
    void clienteComOsAtivaNaoEExcluido() {
        String uuid = criarCliente();
        OsStub.corpoOs = OS_ABERTA;

        autenticado().when().delete(CLIENTES + "/" + uuid).then().statusCode(409)
                .body("detail", containsString("Entregue nem Cancelada"));

        assertAtivo(CLIENTES, uuid);
        // token do proprio Registry, nunca o do chamador
        assertThat(OsStub.consultas).containsExactly("clienteUuid=" + uuid + " | Bearer " + OsStub.TOKEN);
        assertThat(OsStub.corposLogin.get(OsStub.corposLogin.size() - 1))
                .contains("\"registry\"", OsStub.SEGREDO);
    }

    @Test
    void pecaSoEmOsEncerradasEExcluida() {
        String uuid = criarPeca();

        autenticado().when().delete(PECAS + "/" + uuid).then().statusCode(204);

        autenticado().when().get(PECAS + "/" + uuid).then().statusCode(200).body("isActive", equalTo(false));
        assertThat(OsStub.consultas).containsExactly("pecaUuid=" + uuid + " | Bearer " + OsStub.TOKEN);
    }

    @Test
    void pecaEmItemDeOsNaoEncerradaNaoEExcluida() {
        String uuid = criarPeca();
        OsStub.corpoOs = OS_ABERTA;

        autenticado().when().delete(PECAS + "/" + uuid).then().statusCode(409);

        assertAtivo(PECAS, uuid);
    }

    @ParameterizedTest(name = "login {0}, OS {1} {2}")
    @CsvSource(delimiter = ';', value = {
            "401; 200; {}",
            "500; 200; {}",
            "200; 403; {}",
            "200; 500; {}",
            "200; 200; {}",
            "200; 200; nao-e-json",
    })
    void falhaDaOsOuDoLoginDevolve503ENaoExclui(int login, int os, String corpo) {
        String cliente = criarCliente();
        String peca = criarPeca();
        OsStub.statusLogin = login;
        OsStub.statusOs = os;
        OsStub.corpoOs = corpo;

        autenticado().when().delete(CLIENTES + "/" + cliente).then().statusCode(503)
                .body("title", equalTo("Servico indisponivel"));
        autenticado().when().delete(PECAS + "/" + peca).then().statusCode(503);

        assertAtivo(CLIENTES, cliente);
        assertAtivo(PECAS, peca);
    }

    private static void assertAtivo(String base, String uuid) {
        autenticado().when().get(base + "/" + uuid).then().statusCode(200).body("isActive", equalTo(true));
    }

    private static String criarCliente() {
        return autenticado().contentType(ContentType.JSON)
                .body("""
                        {"nome":"Maria","cpf":"52998224725","email":"m@exemplo.com","telefone":"11987654321",
                         "endereco":{"logradouro":"Rua A","numero":"1","cidade":"Sao Paulo","uf":"SP","cep":"01001000"}}
                        """)
                .when().post(CLIENTES)
                .then().statusCode(201).extract().path("uuid");
    }

    private static String criarPeca() {
        return autenticado().contentType(ContentType.JSON)
                .body("{\"codigo\":\"RN031\",\"descricao\":\"Filtro\",\"valorUnitario\":10}")
                .when().post(PECAS)
                .then().statusCode(201).extract().path("uuid");
    }
}
