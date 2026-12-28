package com.fiap.mekano.registry.rest.dto;

/** Corpo da consulta de cliente para o login: o CPF vai no corpo, nunca na URL. */
public record ConsultaClienteRequest(String cpf) {

    @Override
    public String toString() {
        return "ConsultaClienteRequest[cpf=***]";
    }
}
