package com.fiap.mekano.registry.infrastructure.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Auditoria da correcao administrativa de CPF (RN-034): somente insercao.
 */
@Entity
@Table(name = "clientes_correcoes_documento")
@Getter
@Setter
@NoArgsConstructor
public class ClienteCorrecaoDocumentoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cliente_uuid", nullable = false)
    private UUID clienteUuid;

    @Column(name = "valor_anterior", nullable = false, length = 11)
    private String valorAnterior;

    @Column(name = "valor_novo", nullable = false, length = 11)
    private String valorNovo;

    @Column(name = "corrigido_por", nullable = false, length = 100)
    private String corrigidoPor;

    @Column(name = "corrigido_em", nullable = false)
    private LocalDateTime corrigidoEm;
}
