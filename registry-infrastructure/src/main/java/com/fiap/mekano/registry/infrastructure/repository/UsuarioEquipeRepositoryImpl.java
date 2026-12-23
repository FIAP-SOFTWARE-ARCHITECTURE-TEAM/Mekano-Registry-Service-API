package com.fiap.mekano.registry.infrastructure.repository;

import com.fiap.mekano.registry.domain.exception.AppException;
import com.fiap.mekano.registry.domain.exception.Messages;
import com.fiap.mekano.registry.domain.model.UsuarioEquipe;
import com.fiap.mekano.registry.domain.port.out.UsuarioEquipeRepositoryPort;
import com.fiap.mekano.registry.infrastructure.entity.UsuarioEquipeEntity;
import com.fiap.mekano.registry.infrastructure.mapper.UsuarioEquipeEntityMapper;
import jakarta.enterprise.context.ApplicationScoped;
import org.hibernate.exception.ConstraintViolationException;

import java.util.Optional;

@ApplicationScoped
public class UsuarioEquipeRepositoryImpl implements UsuarioEquipeRepositoryPort {

    private final UsuarioEquipePanacheRepository panacheRepository;
    private final UsuarioEquipeEntityMapper mapper;

    public UsuarioEquipeRepositoryImpl(UsuarioEquipePanacheRepository panacheRepository,
                                       UsuarioEquipeEntityMapper mapper) {
        this.panacheRepository = panacheRepository;
        this.mapper = mapper;
    }

    @Override
    public UsuarioEquipe create(UsuarioEquipe usuario, String criadoPor) {
        UsuarioEquipeEntity entity = mapper.toEntity(usuario);
        entity.setCreatedBy(criadoPor);
        try {
            panacheRepository.persist(entity);
            panacheRepository.flush();
        } catch (ConstraintViolationException e) {
            // Corrida contra o indice unico parcial ux_usuarios_equipe_usuario_active (ERR-080).
            throw new AppException(409, Messages.get("usuario.equipe.already.exists", usuario.getUsuario()), e);
        }
        return mapper.toDomain(entity);
    }

    @Override
    public boolean existsActiveByUsuario(String usuario) {
        return panacheRepository.count("usuario = ?1 and isActive = ?2", usuario, true) > 0;
    }

    @Override
    public Optional<UsuarioEquipe> findActiveByUsuario(String usuario) {
        return panacheRepository.find("usuario = ?1 and isActive = ?2", usuario, true)
                .firstResultOptional()
                .map(mapper::toDomain);
    }
}
