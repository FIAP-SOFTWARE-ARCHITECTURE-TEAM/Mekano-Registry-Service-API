package com.fiap.mekano.registry.infrastructure.repository;

import com.fiap.mekano.registry.infrastructure.entity.ClienteCorrecaoDocumentoEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class ClienteCorrecaoDocumentoPanacheRepository
        implements PanacheRepositoryBase<ClienteCorrecaoDocumentoEntity, Long> {
}
