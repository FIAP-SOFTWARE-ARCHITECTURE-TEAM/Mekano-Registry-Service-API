package com.fiap.mekano.registry.infrastructure.mapper;

import com.fiap.mekano.registry.domain.exception.AppException;
import com.fiap.mekano.registry.domain.model.PerfilEquipe;
import com.fiap.mekano.registry.domain.model.UsuarioEquipe;
import com.fiap.mekano.registry.infrastructure.entity.UsuarioEquipeEntity;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class UsuarioEquipeEntityMapper {

    public UsuarioEquipeEntity toEntity(UsuarioEquipe usuario) {
        UsuarioEquipeEntity entity = new UsuarioEquipeEntity();
        entity.setUuid(usuario.getId());
        entity.setUsuario(usuario.getUsuario());
        entity.setNome(usuario.getNome());
        entity.setSenhaHash(usuario.getSenhaHash());
        entity.setPerfil(usuario.getPerfil().getValor());
        entity.setCreatedAt(usuario.getCreatedAt());
        entity.setIsActive(usuario.getIsActive());
        return entity;
    }

    public UsuarioEquipe toDomain(UsuarioEquipeEntity entity) {
        PerfilEquipe perfil = PerfilEquipe.fromValor(entity.getPerfil())
                .orElseThrow(() -> new AppException(500, "Perfil de equipe desconhecido no banco"));
        return UsuarioEquipe.reconstitute(entity.getUuid(), entity.getUsuario(), entity.getNome(),
                entity.getSenhaHash(), perfil, entity.getCreatedAt(), entity.getIsActive());
    }
}
