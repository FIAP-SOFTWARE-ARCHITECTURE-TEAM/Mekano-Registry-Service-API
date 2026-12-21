package com.fiap.mekano.registry.infrastructure.security;

import com.fiap.mekano.registry.domain.port.out.PasswordHasherPort;
import io.quarkus.elytron.security.common.BcryptUtil;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * Hash de senha da equipe com bcrypt (formato modular crypt {@code $2a$12$...},
 * sal aleatorio embutido, nao reversivel). Escolha da task RN-063-6/7 (SECURITY 3:
 * "algoritmo a definir na task"): e autocontido, entao a funcao de login confere
 * a senha so com o hash lido, sem parametros externos.
 */
@ApplicationScoped
public class BcryptPasswordHasher implements PasswordHasherPort {

    /** Custo (2^12 iteracoes); o hash guarda o custo, entao pode subir sem migrar. */
    static final int COST = 12;

    @Override
    public String hash(String senhaEmClaro) {
        return BcryptUtil.bcryptHash(senhaEmClaro, COST);
    }

    @Override
    public boolean matches(String senhaEmClaro, String hash) {
        return senhaEmClaro != null && hash != null && BcryptUtil.matches(senhaEmClaro, hash);
    }
}
