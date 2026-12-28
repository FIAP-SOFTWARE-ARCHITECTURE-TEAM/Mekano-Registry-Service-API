package com.fiap.mekano.registry.rest.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

@Getter
@Setter
@NoArgsConstructor
@Schema(description = "Request de criacao de cliente")
public class CreateClienteRequest {

    @NotBlank(message = "Nome e obrigatorio")
    @Size(max = 255)
    @Schema(required = true, example = "Cliente Exemplo")
    private String nome;

    @NotBlank(message = "CPF e obrigatorio")
    @Pattern(regexp = "^\\d{11}$", message = "CPF deve conter exatamente 11 digitos")
    @Schema(required = true, example = "52998224725")
    private String cpf;

    @NotBlank(message = "Email e obrigatorio")
    @Email(message = "Email deve ter formato valido")
    @Size(max = 255)
    @Schema(required = true, example = "cliente.exemplo@mekano.com.br")
    private String email;

    @NotBlank(message = "Telefone e obrigatorio: 10 ou 11 digitos, com DDD e sem DDI")
    @Pattern(regexp = "^[0-9]{10,11}$", message = "Telefone deve ter 10 ou 11 digitos, com DDD e sem DDI")
    @Schema(required = true, example = "11999999999", description = "Somente digitos, 10 ou 11, com DDD e sem DDI (RN-061)")
    private String telefone;

    @NotNull(message = "Endereco e obrigatorio")
    @Valid
    @Schema(required = true)
    private EnderecoRequest endereco;
}
