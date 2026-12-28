package com.fiap.mekano.registry.domain.port.in;

/**
 * Comando de cadastro de usuario da equipe (RN-063, proposto). A senha chega em
 * claro somente aqui; {@code toString} nao a expoe. {@code criadoPor} e o ator
 * autenticado (administrador) para a auditoria.
 */
public record CreateUsuarioEquipeCommand(String usuario, String nome, String senha, String perfil, String criadoPor) {

    @Override
    public String toString() {
        return "CreateUsuarioEquipeCommand[usuario=" + usuario + ", perfil=" + perfil + "]";
    }
}
