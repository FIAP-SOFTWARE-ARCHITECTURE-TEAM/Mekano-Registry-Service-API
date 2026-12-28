package com.fiap.mekano.registry.infrastructure.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/**
 * Usuario da equipe (tabela {@code usuarios_equipe}, nome proposto, RN-063).
 * A senha existe somente como hash com sal; nao ha coluna de senha em claro.
 */
@Entity
@Table(name = "usuarios_equipe")
@Getter
@Setter
@NoArgsConstructor
public class UsuarioEquipeEntity extends BaseEntity {

    @Column(name = "uuid", nullable = false, unique = true)
    private UUID uuid;

    @Column(name = "usuario", nullable = false, length = 50)
    private String usuario;

    @Column(name = "nome", nullable = false, length = 150)
    private String nome;

    @Column(name = "senha_hash", nullable = false, length = 255)
    private String senhaHash;

    @Column(name = "perfil", nullable = false, length = 30)
    private String perfil;

    @Override
    public String toString() {
        return "UsuarioEquipeEntity[uuid=" + uuid + ", usuario=" + usuario + ", perfil=" + perfil + "]";
    }
}
