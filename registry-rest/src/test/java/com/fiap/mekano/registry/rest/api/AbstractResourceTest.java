package com.fiap.mekano.registry.rest.api;

import com.fiap.mekano.registry.infrastructure.repository.ClienteCorrecaoDocumentoPanacheRepository;
import com.fiap.mekano.registry.infrastructure.repository.ClientePanacheRepository;
import com.fiap.mekano.registry.infrastructure.repository.PecaPanacheRepository;
import com.fiap.mekano.registry.infrastructure.repository.ServicoPanacheRepository;
import com.fiap.mekano.registry.infrastructure.repository.UsuarioEquipePanacheRepository;
import com.fiap.mekano.registry.infrastructure.repository.VeiculoPanacheRepository;
import io.quarkus.narayana.jta.QuarkusTransaction;
import jakarta.inject.Inject;
import io.restassured.specification.RequestSpecification;
import com.fiap.mekano.registry.rest.security.JwtTestTokens;
import org.junit.jupiter.api.BeforeEach;

/**
 * Base para testes REST: limpa as tabelas antes de cada teste.
 */
abstract class AbstractResourceTest {

    @Inject
    ClientePanacheRepository clientePanacheRepository;

    @Inject
    VeiculoPanacheRepository veiculoPanacheRepository;

    @Inject
    PecaPanacheRepository pecaPanacheRepository;

    @Inject
    ServicoPanacheRepository servicoPanacheRepository;

    @Inject
    UsuarioEquipePanacheRepository usuarioEquipePanacheRepository;

    @Inject
    ClienteCorrecaoDocumentoPanacheRepository correcaoDocumentoPanacheRepository;

    @BeforeEach
    void limparBanco() {
        QuarkusTransaction.requiringNew().run(() -> {
            usuarioEquipePanacheRepository.deleteAll();
            correcaoDocumentoPanacheRepository.deleteAll();
            pecaPanacheRepository.deleteAll();
            servicoPanacheRepository.deleteAll();
            veiculoPanacheRepository.deleteAll();
            clientePanacheRepository.deleteAll();
        });
    }

    /** Requisicao autenticada como administrador (herda os perfis da equipe, RN-046). */
    static RequestSpecification autenticado() {
        return io.restassured.RestAssured.given().auth().oauth2(JwtTestTokens.administrador());
    }

    /** Requisicao autenticada com o token do perfil ou servico informado (claim groups). */
    static RequestSpecification comPerfil(String perfil) {
        return io.restassured.RestAssured.given().auth().oauth2(JwtTestTokens.comPerfil(perfil));
    }
}
