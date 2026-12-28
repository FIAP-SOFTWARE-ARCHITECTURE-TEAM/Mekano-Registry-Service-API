package com.fiap.mekano.registry.rest.api;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;

/** Rotas internas da funcao de login (API_CONTRACTS 4.12 e 4.13; CR-011, ADR-025). */
@QuarkusTest
class AuthInternalResourceTest extends AbstractResourceTest {

    private static final String CONSULTA = "/api/v4/internal/auth/clientes/consulta";
    private static final String VERIFICACAO = "/api/v4/internal/auth/equipe/verificacao";
    private static final String CPF = "52998224725";
    private static final String SENHA = "Senha@Teste123";

    private static ValidatableResponse login(String caminho, Map<String, String> corpo) {
        return comPerfil("service:auth").contentType("application/json").body(corpo)
                .when().post(caminho).then();
    }

    private static String cadastrarCliente() {
        return autenticado().contentType("application/json")
                .body(Map.of("nome", "Maria Login", "cpf", CPF, "email", "maria@teste.com",
                        "telefone", "11987654321",
                        "endereco", Map.of("logradouro", "Rua A", "numero", "1", "cidade", "Sao Paulo",
                                "uf", "SP", "cep", "01001000")))
                .when().post("/api/v4/clientes")
                .then().statusCode(201)
                .extract().path("uuid");
    }

    private static String cadastrarUsuario() {
        return autenticado().contentType("application/json")
                .body(Map.of("usuario", "joao.login", "nome", "Joao", "senha", SENHA, "perfil", "mecanico"))
                .when().post("/api/v4/usuarios-equipe")
                .then().statusCode(201)
                .extract().path("uuid");
    }

    @Test
    void consultaDevolveSoOsDadosDoLogin() {
        String uuid = cadastrarCliente();

        login(CONSULTA, Map.of("cpf", CPF))
                .statusCode(200)
                .body("uuid", equalTo(uuid))
                .body("nome", equalTo("Maria Login"))
                .body("ativo", equalTo(true))
                .body("perfil", equalTo("cliente"))
                .body("cpf", nullValue())
                .body("email", nullValue());
    }

    @Test
    void clienteInativoVemComAtivoFalso() {
        String uuid = cadastrarCliente();
        io.quarkus.narayana.jta.QuarkusTransaction.requiringNew().run(() ->
                clientePanacheRepository.update("isActive = false where uuid = ?1", java.util.UUID.fromString(uuid)));

        login(CONSULTA, Map.of("cpf", CPF)).statusCode(200).body("ativo", equalTo(false));
    }

    @Test
    void cpfSemCadastroResponde404Marcado() {
        login(CONSULTA, Map.of("cpf", "11144477735"))
                .statusCode(404)
                .header(AuthInternalResource.RESULTADO, "not-found")
                .body(not(containsString("11144477735")));
    }

    @Test
    void credencialValidaDevolveIdentidadeSemHash() {
        String uuid = cadastrarUsuario();

        login(VERIFICACAO, Map.of("usuario", "joao.login", "senha", SENHA))
                .statusCode(200)
                .body("uuid", equalTo(uuid))
                .body("nome", equalTo("Joao"))
                .body("perfil", equalTo("mecanico"))
                .body("senhaHash", nullValue())
                .body(not(containsString("$2a$")));
    }

    @Test
    void usuarioInexistenteESenhaErradaRespondemIgual() {
        cadastrarUsuario();

        for (Map<String, String> corpo : new Map[]{
                Map.of("usuario", "joao.login", "senha", "errada"),
                Map.of("usuario", "nao.existe", "senha", SENHA),
                Map.of("usuario", "joao.login", "senha", SENHA + "x".repeat(80))}) {
            login(VERIFICACAO, corpo)
                    .statusCode(401)
                    .header(AuthInternalResource.RESULTADO, "invalid-credentials")
                    .body("detail", equalTo("Usuario ou senha invalidos"));
        }
    }

    @Test
    void camposAusentesRespondem400() {
        login(CONSULTA, Map.of()).statusCode(400);
        login(VERIFICACAO, Map.of("usuario", "joao.login")).statusCode(400);
        login(VERIFICACAO, Map.of("senha", SENHA)).statusCode(400);
    }

    @Test
    void administradorEOutrosServicosRecebem403() {
        for (String perfil : new String[]{"administrador", "recepcionista", "cliente", "service:os"}) {
            comPerfil(perfil).contentType("application/json").body(Map.of("cpf", CPF))
                    .when().post(CONSULTA).then().statusCode(403);
            comPerfil(perfil).contentType("application/json").body(Map.of("usuario", "a", "senha", "b"))
                    .when().post(VERIFICACAO).then().statusCode(403);
        }
    }
}
