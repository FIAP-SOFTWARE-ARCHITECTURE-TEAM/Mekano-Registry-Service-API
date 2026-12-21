package com.fiap.mekano.registry.domain.model;

import com.fiap.mekano.registry.domain.exception.AppException;
import com.fiap.mekano.registry.domain.exception.Messages;
import com.fiap.mekano.registry.domain.valueobject.Cpf;
import com.fiap.mekano.registry.domain.valueobject.Email;
import com.fiap.mekano.registry.domain.valueobject.Endereco;
import com.fiap.mekano.registry.domain.valueobject.Telefone;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entidade de dominio Cliente - POJO puro, sem anotacoes JPA.
 *
 * <p>Criacao apenas via {@link #create} ou {@link #reconstitute}. Pessoa fisica
 * identificada so pelo CPF (ADR-016, RN-030): nao ha tipo de pessoa nem CNPJ. O
 * CPF so muda pela correcao administrativa ({@link #corrigirCpf}); os demais
 * dados cadastrais podem ser atualizados. O perfil do cliente e sempre
 * {@code cliente}, fica so no banco e nao e exposto pelo dominio (RN-062).
 */
@Getter
@Builder(access = AccessLevel.PRIVATE)
@ToString
public class Cliente {

    private final UUID id;
    private String nome;
    private Cpf cpf;
    private Email email;
    private Telefone telefone;
    private Endereco endereco;
    private final LocalDateTime createdAt;
    private final Boolean isActive;

    public static Cliente create(
            String nome,
            String cpfValue,
            String emailValue,
            String telefoneValue,
            String logradouro,
            String numero,
            String complemento,
            String bairro,
            String cidade,
            String uf,
            String cep) {

        validarNome(nome);

        return Cliente.builder()
                .id(UUID.randomUUID())
                .nome(nome.strip())
                .cpf(new Cpf(cpfValue))
                .email(new Email(emailValue))
                .telefone(new Telefone(telefoneValue))
                .endereco(new Endereco(logradouro, numero, complemento, bairro, cidade, uf, cep))
                .createdAt(LocalDateTime.now())
                .isActive(true)
                .build();
    }

    public static Cliente reconstitute(
            UUID id,
            String nome,
            String cpfValue,
            String emailValue,
            String telefoneValue,
            String logradouro,
            String numero,
            String complemento,
            String bairro,
            String cidade,
            String uf,
            String cep,
            LocalDateTime createdAt,
            Boolean isActive) {

        return Cliente.builder()
                .id(id)
                .nome(nome)
                .cpf(new Cpf(cpfValue))
                .email(new Email(emailValue))
                .telefone(toTelefone(telefoneValue))
                .endereco(new Endereco(logradouro, numero, complemento, bairro, cidade, uf, cep))
                .createdAt(createdAt)
                .isActive(isActive == null ? Boolean.TRUE : isActive)
                .build();
    }

    public void atualizar(
            String nome,
            String emailValue,
            String telefoneValue,
            String logradouro,
            String numero,
            String complemento,
            String bairro,
            String cidade,
            String uf,
            String cep) {

        validarNome(nome);
        this.nome = nome.strip();
        this.email = new Email(emailValue);
        this.telefone = new Telefone(telefoneValue);
        this.endereco = new Endereco(logradouro, numero, complemento, bairro, cidade, uf, cep);
    }

    /**
     * Correcao administrativa do CPF (RN-034, RN-058): unico caminho que muda o
     * CPF; a edicao comum ({@link #atualizar}) nao o altera.
     */
    public void corrigirCpf(String novoCpf) {
        this.cpf = new Cpf(novoCpf);
    }

    private static void validarNome(String nome) {
        if (nome == null || nome.isBlank()) {
            throw new AppException(400, Messages.get("cliente.nome.required"));
        }
    }

    /** So a reconstituicao tolera telefone ausente (registro legado); cadastro e edicao exigem (RN-061). */
    private static Telefone toTelefone(String value) {
        return value != null && !value.isBlank() ? new Telefone(value) : null;
    }
}
