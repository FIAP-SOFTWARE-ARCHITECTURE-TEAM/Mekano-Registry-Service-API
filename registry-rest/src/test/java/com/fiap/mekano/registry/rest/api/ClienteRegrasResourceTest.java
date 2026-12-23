package com.fiap.mekano.registry.rest.api;

import com.fiap.mekano.registry.infrastructure.entity.ClienteCorrecaoDocumentoEntity;
import com.fiap.mekano.registry.rest.security.JwtTestTokens;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;

/**
 * Cenarios de ACCEPTANCE_CRITERIA das RNs 030, 032, 034, 035, 058, 061 e 062 no
 * Registry (cliente so pessoa fisica por CPF, telefone obrigatorio, perfil fixo).
 */
@QuarkusTest
class ClienteRegrasResourceTest extends AbstractResourceTest {

    private static final String BASE = "/api/v4/clientes";
    private static final String CPF_MARIA = "52998224725";
    private static final String CPF_JOAO = "11144477735";

    // --- RN-030: so pessoa fisica, identificada por CPF -----------------------------------

    @Test
    void cadastraPessoaFisicaComCpfValidoETelefone() {
        post(clienteJson("Maria", CPF_MARIA, "11987654321"))
                .statusCode(201)
                .body("cpf", is(CPF_MARIA))
                .body("telefone", is("11987654321"))
                .body("tipoPessoa", nullValue())
                .body("cnpj", nullValue());
    }

    @Test
    void naoAceitaCadastroComCnpjOuTipoDePessoaNoLugarDoCpf() {
        post("""
                {"nome":"Empresa","tipoPessoa":"PJ","cnpj":"11222333000181","email":"e@e.com","telefone":"1133334444",
                 "endereco":{"logradouro":"Rua","cidade":"SP","uf":"SP","cep":"01001000"}}
                """).statusCode(400).contentType(containsString("application/problem+json"));
        assertThat(clientePanacheRepository.count()).isZero();
    }

    // --- RN-058: CPF valido e unico --------------------------------------------------------

    @Test
    void cpfComDigitosVerificadoresInvalidosRetorna400() {
        post(clienteJson("Maria", "12345678900", "11987654321")).statusCode(400);
        post(clienteJson("Maria", "11111111111", "11987654321")).statusCode(400);
        assertThat(clientePanacheRepository.count()).isZero();
    }

    @Test
    void cpfDeOutroClienteAtivoRetorna409MasInativoLiberaOCpf() {
        post(clienteJson("Maria", CPF_MARIA, "11987654321")).statusCode(201);
        post(clienteJson("Outra", CPF_MARIA, "11987654322")).statusCode(409);
        assertThat(clientePanacheRepository.count()).isEqualTo(1);
    }

    // --- RN-061: telefone obrigatorio, 10 ou 11 digitos, sem DDI nem mascara ----------------

    @Test
    void cadastroSemTelefoneRetorna400ENadaEGravado() {
        post(clienteJson("Maria", CPF_MARIA, null))
                .statusCode(400)
                .contentType(containsString("application/problem+json"))
                .body("detail", containsString("elefone"));
        assertThat(clientePanacheRepository.count()).isZero();
    }

    @Test
    void aceitaTelefoneFixoOuCelularEGuardaSemDdi() {
        post(clienteJson("Maria", CPF_MARIA, "1133334444")).statusCode(201).body("telefone", is("1133334444"));
        post(clienteJson("Joao", CPF_JOAO, "11987654321")).statusCode(201).body("telefone", is("11987654321"));
    }

    @Test
    void telefoneForaDoFormatoRetorna400ENadaEGravado() {
        for (String telefone : new String[]{"119999999", "119876543210", "5511987654321", "(11) 98765-4321",
                "11 98765-4321", "1198765432a", "", "   "}) {
            post(clienteJson("Maria", CPF_MARIA, telefone))
                    .statusCode(400)
                    .contentType(containsString("application/problem+json"));
        }
        assertThat(clientePanacheRepository.count()).isZero();
    }

    @Test
    void edicaoExigeTelefoneNoMesmoFormato() {
        String uuid = post(clienteJson("Maria", CPF_MARIA, "11987654321")).statusCode(201).extract().path("uuid");

        put(uuid, "{\"nome\":\"Maria\",\"email\":\"m@e.com\",\"endereco\":" + ENDERECO + "}").statusCode(400);
        put(uuid, "{\"nome\":\"Maria\",\"email\":\"m@e.com\",\"telefone\":\"(11) 98765-4321\",\"endereco\":" + ENDERECO + "}")
                .statusCode(400);
        put(uuid, "{\"nome\":\"Maria\",\"email\":\"m@e.com\",\"telefone\":\"5511987654321\",\"endereco\":" + ENDERECO + "}")
                .statusCode(400);

        put(uuid, "{\"nome\":\"Maria\",\"email\":\"m@e.com\",\"telefone\":\"1133334444\",\"endereco\":" + ENDERECO + "}")
                .statusCode(200).body("telefone", is("1133334444"));
        autenticado().when().get(BASE + "/" + uuid).then().body("telefone", is("1133334444"));
    }

    // --- RN-062: o perfil do cliente nao e exposto nem editavel pela API -----------------------

    @Test
    void apiNaoExpoeNemAceitaPerfilDoCliente() {
        String resposta = post("""
                {"nome":"Maria","cpf":"52998224725","email":"m@e.com","telefone":"11987654321","perfis":"administrador",
                 "perfil":"administrador","groups":["administrador"],"endereco":%s}
                """.formatted(ENDERECO)).statusCode(201)
                .body("perfis", nullValue()).body("perfil", nullValue()).body("groups", nullValue())
                .extract().asString();
        assertThat(resposta).doesNotContain("administrador");

        String uuid = autenticado().when().get(BASE).then().extract().path("content[0].uuid");
        put(uuid, "{\"nome\":\"Maria\",\"email\":\"m@e.com\",\"telefone\":\"11987654321\",\"perfis\":\"administrador\","
                + "\"endereco\":" + ENDERECO + "}").statusCode(200).body("perfis", nullValue());
        // nenhuma rota de alteracao de perfil existe
        autenticado().contentType(ContentType.JSON).body("{\"perfil\":\"administrador\"}")
                .when().patch(BASE + "/" + uuid + "/perfil").then().statusCode(404);
    }

    // --- RN-035: numero e bairro opcionais -----------------------------------------------------

    @Test
    void enderecoComNumeroEBairroOpcionais() {
        post("""
                {"nome":"Maria","cpf":"52998224725","email":"m@e.com","telefone":"11987654321",
                 "endereco":{"logradouro":"Rua A","cidade":"Sao Paulo","uf":"SP","cep":"01001-000"}}
                """).statusCode(201)
                .body("endereco.numero", nullValue())
                .body("endereco.bairro", nullValue());
    }

    // --- RN-032: inativacao em cascata -----------------------------------------------------------

    @Test
    void excluirClienteInativaSeusVeiculosEReativarVeiculoExigeClienteAtivo() {
        String cliente = post(clienteJson("Maria", CPF_MARIA, "11987654321")).statusCode(201).extract().path("uuid");
        String veiculo = autenticado().contentType(ContentType.JSON)
                .body("{\"clienteUuid\":\"" + cliente + "\",\"placa\":\"ABC1D23\",\"marca\":\"VW\",\"modelo\":\"Gol\",\"ano\":2020}")
                .when().post("/api/v4/veiculos").then().statusCode(201).extract().path("uuid");

        autenticado().when().delete(BASE + "/" + cliente).then().statusCode(204);

        autenticado().when().get("/api/v4/veiculos/" + veiculo).then().statusCode(200).body("isActive", is(false));
        // RN-033: o cliente inativo continua consultavel, com isActive=false
        autenticado().when().get(BASE + "/" + cliente).then().statusCode(200).body("isActive", is(false));

        autenticado().when().patch("/api/v4/veiculos/" + veiculo + "/reativar").then().statusCode(409);

        autenticado().when().patch(BASE + "/" + cliente + "/reativar").then().statusCode(204);
        autenticado().when().patch("/api/v4/veiculos/" + veiculo + "/reativar").then().statusCode(204);
        autenticado().when().get("/api/v4/veiculos/" + veiculo).then().body("isActive", is(true));
    }

    // --- RN-034 / RN-058: correcao administrativa do CPF -------------------------------------------

    @Test
    void administradorCorrigeOCpfEFicaAuditado() {
        String uuid = post(clienteJson("Maria", CPF_MARIA, "11987654321")).statusCode(201).extract().path("uuid");

        corrigir(uuid, JwtTestTokens.administrador(), CPF_JOAO)
                .statusCode(200).body("cpf", is(CPF_JOAO)).body("nome", is("Maria"));

        autenticado().when().get(BASE + "/" + uuid).then().body("cpf", is(CPF_JOAO));
        List<ClienteCorrecaoDocumentoEntity> auditoria = correcaoDocumentoPanacheRepository.listAll();
        assertThat(auditoria).singleElement().satisfies(linha -> {
            assertThat(linha.getValorAnterior()).isEqualTo(CPF_MARIA);
            assertThat(linha.getValorNovo()).isEqualTo(CPF_JOAO);
            assertThat(linha.getCorrigidoPor()).isEqualTo("0f4b8c1e-0000-4000-8000-000000000001");
            assertThat(linha.getCorrigidoEm()).isNotNull();
        });
    }

    @Test
    void correcaoDeCpfExigeAdministrador() {
        String uuid = post(clienteJson("Maria", CPF_MARIA, "11987654321")).statusCode(201).extract().path("uuid");

        corrigir(uuid, null, CPF_JOAO).statusCode(401).contentType(containsString("application/problem+json"));
        for (String perfil : new String[]{"recepcionista", "mecanico", "almoxarife", "cliente"}) {
            corrigir(uuid, JwtTestTokens.comPerfil(perfil), CPF_JOAO)
                    .statusCode(403).body("detail", containsString("administrador"));
        }
        autenticado().when().get(BASE + "/" + uuid).then().body("cpf", is(CPF_MARIA));
        assertThat(correcaoDocumentoPanacheRepository.count()).isZero();
    }

    @Test
    void correcaoValidaDigitosEUnicidadeEntreAtivos() {
        String maria = post(clienteJson("Maria", CPF_MARIA, "11987654321")).statusCode(201).extract().path("uuid");
        post(clienteJson("Joao", CPF_JOAO, "11987654322")).statusCode(201);
        String admin = JwtTestTokens.administrador();

        corrigir(maria, admin, "12345678900").statusCode(400);
        corrigir(maria, admin, "").statusCode(400);
        corrigir(maria, admin, CPF_JOAO).statusCode(409).contentType(containsString("application/problem+json"));
        corrigir("00000000-0000-0000-0000-000000000000", admin, "39053344705").statusCode(404);

        autenticado().when().get(BASE + "/" + maria).then().body("cpf", is(CPF_MARIA));
        assertThat(correcaoDocumentoPanacheRepository.count()).isZero();
    }

    @Test
    void edicaoComumNaoAlteraOCpf() {
        String uuid = post(clienteJson("Maria", CPF_MARIA, "11987654321")).statusCode(201).extract().path("uuid");

        put(uuid, "{\"nome\":\"Maria\",\"cpf\":\"" + CPF_JOAO + "\",\"email\":\"m@e.com\",\"telefone\":\"11987654321\","
                + "\"endereco\":" + ENDERECO + "}").statusCode(200).body("cpf", is(CPF_MARIA));
    }

    // --- util -----------------------------------------------------------------------------------------

    private static final String ENDERECO =
            "{\"logradouro\":\"Rua A\",\"cidade\":\"Sao Paulo\",\"uf\":\"SP\",\"cep\":\"01001000\"}";

    private static ValidatableResponse post(String corpo) {
        return autenticado().contentType(ContentType.JSON).body(corpo).when().post(BASE).then();
    }

    private static ValidatableResponse put(String uuid, String corpo) {
        return autenticado().contentType(ContentType.JSON).body(corpo).when().put(BASE + "/" + uuid).then();
    }

    private static ValidatableResponse corrigir(String uuid, String token, String valorNovo) {
        var requisicao = given().contentType(ContentType.JSON).body("{\"valorNovo\":\"" + valorNovo + "\"}");
        if (token != null) {
            requisicao = requisicao.auth().oauth2(token);
        }
        return requisicao.when().patch(BASE + "/" + uuid + "/documento").then();
    }

    private static String clienteJson(String nome, String cpf, String telefone) {
        String tel = telefone == null ? "" : "\"telefone\":\"" + telefone + "\",";
        return "{\"nome\":\"" + nome + "\",\"cpf\":\"" + cpf + "\",\"email\":\"cliente@example.com\"," + tel
                + "\"endereco\":" + ENDERECO + "}";
    }
}
