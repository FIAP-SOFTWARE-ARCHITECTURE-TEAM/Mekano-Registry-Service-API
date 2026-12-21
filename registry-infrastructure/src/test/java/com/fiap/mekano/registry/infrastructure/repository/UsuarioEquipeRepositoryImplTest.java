package com.fiap.mekano.registry.infrastructure.repository;

import com.fiap.mekano.registry.domain.exception.AppException;
import com.fiap.mekano.registry.domain.model.PerfilEquipe;
import com.fiap.mekano.registry.domain.model.UsuarioEquipe;
import com.fiap.mekano.registry.domain.port.out.UsuarioEquipeRepositoryPort;
import com.fiap.mekano.registry.infrastructure.entity.UsuarioEquipeEntity;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@QuarkusTest
@TestTransaction
class UsuarioEquipeRepositoryImplTest {

    private static final String HASH = "$2a$12$hash-de-teste";

    @Inject
    UsuarioEquipeRepositoryPort repository;

    @Inject
    UsuarioEquipePanacheRepository panache;

    @Test
    void deveGravarSomenteOHashEAuditarQuemCadastrou() {
        UsuarioEquipe salvo = repository.create(
                UsuarioEquipe.create("maria", "Maria Souza", HASH, "almoxarife"), "admin-uuid");

        assertThat(salvo.getId()).isNotNull();
        assertThat(salvo.getPerfil()).isEqualTo(PerfilEquipe.ALMOXARIFE);
        UsuarioEquipeEntity entity = panache.find("uuid = ?1", salvo.getId()).firstResult();
        assertThat(entity.getSenhaHash()).isEqualTo(HASH);
        assertThat(entity.getCreatedBy()).isEqualTo("admin-uuid");
        assertThat(entity.getIsActive()).isTrue();
        assertThat(entity.toString()).doesNotContain(HASH);
    }

    @Test
    void deveBuscarSoUsuarioAtivo() {
        repository.create(UsuarioEquipe.create("maria", "Maria", HASH, "mecanico"), "admin");

        assertThat(repository.existsActiveByUsuario("maria")).isTrue();
        assertThat(repository.findActiveByUsuario("maria")).get()
                .extracting(UsuarioEquipe::getUsuario).isEqualTo("maria");
        assertThat(repository.existsActiveByUsuario("outro")).isFalse();
        assertThat(repository.findActiveByUsuario("outro")).isEmpty();

        UsuarioEquipeEntity entity = panache.find("usuario = ?1", "maria").firstResult();
        entity.setIsActive(false);
        panache.flush();

        assertThat(repository.existsActiveByUsuario("maria")).isFalse();
        assertThat(repository.findActiveByUsuario("maria")).isEmpty();
    }

    @Test
    void deveFalharAoReconstituirPerfilDesconhecidoDoBanco() {
        repository.create(UsuarioEquipe.create("maria", "Maria", HASH, "mecanico"), "admin");
        UsuarioEquipeEntity entity = panache.find("usuario = ?1", "maria").firstResult();
        entity.setPerfil("cliente");
        panache.flush();

        assertThatThrownBy(() -> repository.findActiveByUsuario("maria"))
                .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(500));
    }
}
