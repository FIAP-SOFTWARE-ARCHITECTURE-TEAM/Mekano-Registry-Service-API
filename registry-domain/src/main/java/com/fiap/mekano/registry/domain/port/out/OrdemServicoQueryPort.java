package com.fiap.mekano.registry.domain.port.out;

import java.util.UUID;

/**
 * Consulta à OS antes de excluir cliente ou peça (RN-031). Se a OS (ou o login de serviço) não
 * responder como esperado, a implementação lança {@code AppException} 503 e nada é excluído.
 */
public interface OrdemServicoQueryPort {

    boolean existeNaoEncerradaDoCliente(UUID clienteUuid);

    boolean existeNaoEncerradaComPeca(UUID pecaUuid);
}
