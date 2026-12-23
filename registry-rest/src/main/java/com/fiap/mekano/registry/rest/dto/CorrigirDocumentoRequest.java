package com.fiap.mekano.registry.rest.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

@Getter
@Setter
@NoArgsConstructor
@Schema(description = "Correcao do CPF do cliente (somente administrador, RN-034)")
public class CorrigirDocumentoRequest {

    @Schema(required = true, example = "11144477735", description = "Novo CPF (11 digitos)")
    private String valorNovo;
}
