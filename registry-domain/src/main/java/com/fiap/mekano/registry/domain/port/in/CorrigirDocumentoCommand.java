package com.fiap.mekano.registry.domain.port.in;

/**
 * Comando de correcao administrativa do CPF (RN-034). {@code corrigidoPor} e o
 * administrador autenticado (claim do JWT).
 */
public record CorrigirDocumentoCommand(String valorNovo, String corrigidoPor) {
}
