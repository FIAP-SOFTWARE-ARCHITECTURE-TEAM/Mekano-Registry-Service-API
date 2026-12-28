package com.fiap.mekano.registry.infrastructure.repository;

import com.fiap.mekano.registry.infrastructure.entity.UsuarioEquipeEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class UsuarioEquipePanacheRepository implements PanacheRepositoryBase<UsuarioEquipeEntity, Long> {
}
