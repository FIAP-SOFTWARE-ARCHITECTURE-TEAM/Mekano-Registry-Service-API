package com.fiap.mekano.registry.domain.model;

import com.fiap.mekano.registry.domain.exception.AppException;
import com.fiap.mekano.registry.domain.exception.Messages;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Usuario da equipe (mecanico, recepcao, almoxarife ou administrador) que entra
 * com usuario e senha (RN-063). A senha existe aqui somente como hash com sal;
 * a senha em claro nunca entra no dominio.
 */
@Getter
@Builder(access = AccessLevel.PRIVATE)
public class UsuarioEquipe {

    public static final int USUARIO_MAX = 50;
    public static final int NOME_MAX = 150;

    private final UUID id;
    private final String usuario;
    private final String nome;
    private final String senhaHash;
    private final PerfilEquipe perfil;
    private final LocalDateTime createdAt;
    private final Boolean isActive;

    /** Valida os dados do cadastro (ERR-018) e devolve o usuario normalizado (sem espacos nas pontas). */
    public static String validarCadastro(String usuario, String nome, String perfil) {
        String usuarioNormalizado = obrigatorio(usuario, USUARIO_MAX, "usuario.equipe.usuario.required");
        obrigatorio(nome, NOME_MAX, "usuario.equipe.nome.required");
        if (PerfilEquipe.fromValor(perfil == null ? null : perfil.strip()).isEmpty()) {
            throw new AppException(400, Messages.get("usuario.equipe.perfil.invalid"));
        }
        return usuarioNormalizado;
    }

    /** Cadastro de usuario novo: ativo, com a senha ja convertida em hash. */
    public static UsuarioEquipe create(String usuario, String nome, String senhaHash, String perfil) {
        String usuarioNormalizado = obrigatorio(usuario, USUARIO_MAX, "usuario.equipe.usuario.required");
        String nomeNormalizado = obrigatorio(nome, NOME_MAX, "usuario.equipe.nome.required");
        if (senhaHash == null || senhaHash.isBlank()) {
            throw new AppException(500, "Hash da senha ausente");
        }
        return UsuarioEquipe.builder()
                .id(UUID.randomUUID())
                .usuario(usuarioNormalizado)
                .nome(nomeNormalizado)
                .senhaHash(senhaHash)
                .perfil(PerfilEquipe.fromValor(perfil == null ? null : perfil.strip())
                        .orElseThrow(() -> new AppException(400, Messages.get("usuario.equipe.perfil.invalid"))))
                .createdAt(LocalDateTime.now())
                .isActive(true)
                .build();
    }

    public static UsuarioEquipe reconstitute(UUID id, String usuario, String nome, String senhaHash,
                                             PerfilEquipe perfil, LocalDateTime createdAt, Boolean isActive) {
        return UsuarioEquipe.builder()
                .id(id)
                .usuario(usuario)
                .nome(nome)
                .senhaHash(senhaHash)
                .perfil(perfil)
                .createdAt(createdAt)
                .isActive(isActive == null ? Boolean.TRUE : isActive)
                .build();
    }

    /** Valida a senha em claro (so presenca e tamanho); o hash e feito pela aplicacao. */
    public static String validarSenha(String senha) {
        if (senha == null || senha.isBlank() || senha.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new AppException(400, Messages.get("usuario.equipe.senha.required"));
        }
        return senha;
    }

    private static String obrigatorio(String valor, int max, String chaveMensagem) {
        if (valor == null || valor.isBlank() || valor.strip().length() > max) {
            throw new AppException(400, Messages.get(chaveMensagem));
        }
        return valor.strip();
    }

    /** Evita vazar o hash em logs acidentais. */
    @Override
    public String toString() {
        return "UsuarioEquipe[id=" + id + ", usuario=" + usuario + ", perfil=" + perfil + "]";
    }
}
