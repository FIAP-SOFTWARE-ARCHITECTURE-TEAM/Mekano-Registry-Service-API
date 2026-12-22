package com.fiap.mekano.registry.application.service;

import com.fiap.mekano.registry.domain.exception.AppException;
import com.fiap.mekano.registry.domain.exception.Messages;
import com.fiap.mekano.registry.domain.model.ClienteLogin;
import com.fiap.mekano.registry.domain.model.UsuarioEquipe;
import com.fiap.mekano.registry.domain.port.in.LoginConsultaServicePort;
import com.fiap.mekano.registry.domain.port.out.ClienteRepositoryPort;
import com.fiap.mekano.registry.domain.port.out.PasswordHasherPort;
import com.fiap.mekano.registry.domain.port.out.UsuarioEquipeRepositoryPort;
import io.quarkus.runtime.Startup;
import jakarta.enterprise.context.ApplicationScoped;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

/**
 * Consultas da funcao de login (CR-011, ADR-025). A senha e conferida aqui e o hash
 * nao sai do Registry. CPF, usuario e senha nunca vao para log.
 */
@Startup
@ApplicationScoped
public class LoginConsultaService implements LoginConsultaServicePort {

    /** Limite do bcrypt: o cadastro recusa senhas maiores (ERR-018). */
    private static final int SENHA_MAX_BYTES = 72;

    private final ClienteRepositoryPort clienteRepository;
    private final UsuarioEquipeRepositoryPort usuarioRepository;
    private final PasswordHasherPort passwordHasher;

    /**
     * Hash de um valor aleatorio descartado, gerado na inicializacao com o mesmo
     * custo das senhas reais. Usuario inexistente gasta o mesmo tempo de uma senha
     * errada, sem revelar o que existe.
     */
    private final String hashFicticio;

    public LoginConsultaService(ClienteRepositoryPort clienteRepository,
                                UsuarioEquipeRepositoryPort usuarioRepository,
                                PasswordHasherPort passwordHasher) {
        this.clienteRepository = clienteRepository;
        this.usuarioRepository = usuarioRepository;
        this.passwordHasher = passwordHasher;
        this.hashFicticio = passwordHasher.hash(UUID.randomUUID().toString());
    }

    @Override
    public Optional<ClienteLogin> consultarCliente(String cpf) {
        if (cpf == null || cpf.isBlank()) {
            throw new AppException(400, Messages.get("login.cpf.required"));
        }
        return clienteRepository.findLoginByCpf(cpf);
    }

    @Override
    public Optional<UsuarioEquipe> verificarEquipe(String usuario, String senha) {
        if (usuario == null || usuario.isBlank() || senha == null || senha.isEmpty()) {
            throw new AppException(400, Messages.get("login.credenciais.required"));
        }

        Optional<UsuarioEquipe> encontrado = usuarioRepository.findActiveByUsuario(usuario.strip());
        String hash = encontrado.map(UsuarioEquipe::getSenhaHash).orElse(hashFicticio);
        boolean confere = passwordHasher.matches(senha, hash)
                && senha.getBytes(StandardCharsets.UTF_8).length <= SENHA_MAX_BYTES;

        return confere ? encontrado : Optional.empty();
    }
}
