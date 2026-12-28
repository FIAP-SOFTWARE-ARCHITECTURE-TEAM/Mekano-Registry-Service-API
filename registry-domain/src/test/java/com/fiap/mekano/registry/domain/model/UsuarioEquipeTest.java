package com.fiap.mekano.registry.domain.model;

import com.fiap.mekano.registry.domain.exception.AppException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UsuarioEquipeTest {

    private static final String HASH = "$2a$12$hashdemonstracao";

    @Test
    void deveCriarUsuarioAtivoComHashSemExporSenha() {
        UsuarioEquipe usuario = UsuarioEquipe.create("  maria  ", " Maria Souza ", HASH, "recepcionista");

        assertThat(usuario.getId()).isNotNull();
        assertThat(usuario.getUsuario()).isEqualTo("maria");
        assertThat(usuario.getNome()).isEqualTo("Maria Souza");
        assertThat(usuario.getPerfil()).isEqualTo(PerfilEquipe.RECEPCIONISTA);
        assertThat(usuario.getSenhaHash()).isEqualTo(HASH);
        assertThat(usuario.getIsActive()).isTrue();
        assertThat(usuario.toString()).doesNotContain(HASH).contains("maria");
    }

    @Test
    void deveAceitarOsQuatroPerfisDaEquipe() {
        for (String perfil : new String[]{"recepcionista", "mecanico", "almoxarife", "administrador"}) {
            assertThat(UsuarioEquipe.create("u", "Nome", HASH, perfil).getPerfil().getValor()).isEqualTo(perfil);
        }
    }

    @Test
    void deveRejeitarPerfilForaDosQuatroValores() {
        for (String perfil : new String[]{"cliente", "ADMINISTRADOR", "financeiro", "", null, "service:os"}) {
            assertThatThrownBy(() -> UsuarioEquipe.create("u", "Nome", HASH, perfil))
                    .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(400));
            assertThatThrownBy(() -> UsuarioEquipe.validarCadastro("u", "Nome", perfil))
                    .isInstanceOfSatisfying(AppException.class, ex -> assertThat(ex.getStatus()).isEqualTo(400));
        }
    }

    @Test
    void deveRejeitarUsuarioENomeAusentesOuLongos() {
        assertThatThrownBy(() -> UsuarioEquipe.create(null, "Nome", HASH, "mecanico")).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> UsuarioEquipe.create("   ", "Nome", HASH, "mecanico")).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> UsuarioEquipe.create("u".repeat(51), "Nome", HASH, "mecanico"))
                .isInstanceOf(AppException.class);
        assertThatThrownBy(() -> UsuarioEquipe.create("u", null, HASH, "mecanico")).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> UsuarioEquipe.create("u", "n".repeat(151), HASH, "mecanico"))
                .isInstanceOf(AppException.class);
    }

    @Test
    void deveExigirHashDaSenha() {
        assertThatThrownBy(() -> UsuarioEquipe.create("u", "Nome", " ", "mecanico")).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> UsuarioEquipe.create("u", "Nome", null, "mecanico")).isInstanceOf(AppException.class);
    }

    @Test
    void deveValidarSenhaEmClaro() {
        assertThat(UsuarioEquipe.validarSenha("senha-forte")).isEqualTo("senha-forte");
        assertThatThrownBy(() -> UsuarioEquipe.validarSenha(null)).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> UsuarioEquipe.validarSenha("  ")).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> UsuarioEquipe.validarSenha("x".repeat(73))).isInstanceOf(AppException.class);
        assertThat(UsuarioEquipe.validarSenha("x".repeat(72))).hasSize(72);
    }

    @Test
    void reconstituteAssumeAtivoQuandoNulo() {
        UsuarioEquipe usuario = UsuarioEquipe.reconstitute(
                java.util.UUID.randomUUID(), "u", "Nome", HASH, PerfilEquipe.MECANICO,
                java.time.LocalDateTime.now(), null);

        assertThat(usuario.getIsActive()).isTrue();
    }
}
