package com.fiap.mekano.registry.domain.port.out;

/**
 * Porta do hash de senha: algoritmo com sal, nunca reversivel (SECURITY 3).
 */
public interface PasswordHasherPort {

    String hash(String senhaEmClaro);

    boolean matches(String senhaEmClaro, String hash);
}
