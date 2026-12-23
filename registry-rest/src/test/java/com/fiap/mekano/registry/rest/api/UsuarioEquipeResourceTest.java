package com.fiap.mekano.registry.rest.api;

import com.fiap.mekano.registry.infrastructure.entity.UsuarioEquipeEntity;
import com.fiap.mekano.registry.infrastructure.security.BcryptPasswordHasher;
import com.fiap.mekano.registry.rest.security.JwtTestTokens;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

/** RN-063-7 (CR-008): POST /api/v4/usuarios-equipe (rota e campos propostos). */
@QuarkusTest
class UsuarioEquipeResourceTest extends AbstractResourceTest {

    private static final String BASE = "/api/v4/usuarios-equipe";
    private static final String SENHA = "senha-super-secreta-123";

    @Inject
    BcryptPasswordHasher hasher;

    @Test
    void administradorCadastraUsuarioAtivoGuardandoSoOHashESemDevolverASenha() {
        String resposta = cadastrar(JwtTestTokens.administrador(), corpo("maria", "Maria Souza", SENHA, "recepcionista"))
                .statusCode(201)
                .contentType(ContentType.JSON)
                .body("uuid", notNullValue())
                .body("usuario", is("maria"))
                .body("nome", is("Maria Souza"))
                .body("perfil", is("recepcionista"))
                .body("isActive", is(true))
                .body("senha", nullValue())
                .body("senhaHash", nullValue())
                .extract().asString();

        assertThat(resposta).doesNotContain(SENHA).doesNotContain("$2a$");

        UsuarioEquipeEntity gravado = usuarioEquipePanacheRepository.find("usuario = ?1", "maria").firstResult();
        assertThat(gravado.getSenhaHash()).startsWith("$2a$12$").doesNotContain(SENHA);
        assertThat(hasher.matches(SENHA, gravado.getSenhaHash())).isTrue();
        assertThat(gravado.getIsActive()).isTrue();
        assertThat(gravado.getPerfil()).isEqualTo("recepcionista");
        assertThat(gravado.getCreatedBy()).isEqualTo("0f4b8c1e-0000-4000-8000-000000000001");
    }

    @Test
    void devePermitirCadastrarOsQuatroPerfis() {
        for (String perfil : new String[]{"recepcionista", "mecanico", "almoxarife", "administrador"}) {
            cadastrar(JwtTestTokens.administrador(), corpo("u-" + perfil, "Nome " + perfil, SENHA, perfil))
                    .statusCode(201).body("perfil", is(perfil));
        }
        assertThat(usuarioEquipePanacheRepository.count()).isEqualTo(4);
    }

    @Test
    void semTokenRetorna401EmProblemJson() {
        given().contentType(ContentType.JSON).body(corpo("maria", "Maria", SENHA, "mecanico"))
                .when().post(BASE)
                .then().statusCode(401)
                .contentType(containsString("application/problem+json"))
                .body("status", is(401));

        assertThat(usuarioEquipePanacheRepository.count()).isZero();
    }

    @Test
    void tokenInvalidoRetorna401() {
        for (String token : new String[]{
                JwtTestTokens.assinaturaForjada(), JwtTestTokens.expirado(),
                JwtTestTokens.emissorErrado(), JwtTestTokens.audienciaErrada(), "lixo.nao.jwt"}) {
            cadastrar(token, corpo("maria", "Maria", SENHA, "mecanico"))
                    .statusCode(401)
                    .contentType(containsString("application/problem+json"));
        }
        assertThat(usuarioEquipePanacheRepository.count()).isZero();
    }

    @Test
    void quemNaoEAdministradorRecebe403ENadaEGravado() {
        for (String perfil : new String[]{"recepcionista", "mecanico", "almoxarife", "cliente", "service:os", "financeiro"}) {
            cadastrar(JwtTestTokens.comPerfil(perfil), corpo("maria", "Maria", SENHA, "mecanico"))
                    .statusCode(403)
                    .contentType(containsString("application/problem+json"))
                    .body("detail", containsString("administrador"));
        }
        assertThat(usuarioEquipePanacheRepository.count()).isZero();
    }

    @Test
    void naoAdministradorRecebe403MesmoComCorpoInvalido() {
        cadastrar(JwtTestTokens.comPerfil("recepcionista"), "{}").statusCode(403);
    }

    @Test
    void usuarioJaAtivoRetorna409ENadaEGravado() {
        cadastrar(JwtTestTokens.administrador(), corpo("maria", "Maria", SENHA, "mecanico")).statusCode(201);

        cadastrar(JwtTestTokens.administrador(), corpo("maria", "Outra Maria", "outra-senha", "almoxarife"))
                .statusCode(409)
                .contentType(containsString("application/problem+json"))
                .body("detail", containsString("maria"))
                .body("detail", not(containsString("outra-senha")));

        assertThat(usuarioEquipePanacheRepository.count()).isEqualTo(1);
    }

    @Test
    void dadosInvalidosRetornam400ENadaEGravado() {
        String[] corpos = {
                corpo("maria", "Maria", null, "mecanico"),               // sem senha
                corpo("maria", "Maria", "  ", "mecanico"),               // senha em branco
                corpo("maria", "Maria", "x".repeat(73), "mecanico"),     // senha acima do limite do bcrypt
                corpo(null, "Maria", SENHA, "mecanico"),                 // sem usuario
                corpo("maria", null, SENHA, "mecanico"),                 // sem nome
                corpo("maria", "Maria", SENHA, "cliente"),               // perfil de cliente nunca vira equipe
                corpo("maria", "Maria", SENHA, "ADMINISTRADOR"),         // perfil fora dos quatro valores exatos
                corpo("maria", "Maria", SENHA, null),                    // sem perfil
                corpo("u".repeat(51), "Maria", SENHA, "mecanico"),       // usuario acima de 50
                "{}",
                "nao-e-json"
        };
        for (String corpo : corpos) {
            ValidatableResponse resposta = cadastrar(JwtTestTokens.administrador(), corpo);
            resposta.statusCode(org.hamcrest.Matchers.anyOf(is(400), is(415)));
            resposta.body(not(containsString(SENHA)));
        }
        cadastrar(JwtTestTokens.administrador(), corpo("maria", "Maria", null, "mecanico"))
                .statusCode(400)
                .contentType(containsString("application/problem+json"))
                .body("status", is(400));

        assertThat(usuarioEquipePanacheRepository.count()).isZero();
    }

    @Test
    void corpoAusenteRetorna400() {
        given().auth().oauth2(JwtTestTokens.administrador()).contentType(ContentType.JSON)
                .when().post(BASE)
                .then().statusCode(400);
    }

    @Test
    void naoExistemAcoesAlemDoCadastroSemDecisaoDaSpec() {
        // troca de senha, edicao, inativacao e listagem nao foram decididas (ARCHITECTURE 9.2 item 18)
        given().auth().oauth2(JwtTestTokens.administrador()).when().get(BASE).then().statusCode(405);
        given().auth().oauth2(JwtTestTokens.administrador()).contentType(ContentType.JSON).body("{}")
                .when().put(BASE + "/abc").then().statusCode(404);
        given().auth().oauth2(JwtTestTokens.administrador())
                .when().delete(BASE + "/abc").then().statusCode(404);
    }

    private static ValidatableResponse cadastrar(String token, String corpo) {
        var requisicao = given().contentType(ContentType.JSON).body(corpo);
        if (token != null) {
            requisicao = requisicao.auth().oauth2(token);
        }
        return requisicao.when().post(BASE).then();
    }

    private static String corpo(String usuario, String nome, String senha, String perfil) {
        return "{"
                + campo("usuario", usuario) + ","
                + campo("nome", nome) + ","
                + campo("senha", senha) + ","
                + campo("perfil", perfil)
                + "}";
    }

    private static String campo(String nome, String valor) {
        return "\"" + nome + "\":" + (valor == null ? "null" : "\"" + valor + "\"");
    }
}
