package com.fiap.mekano.registry.rest.api;

import com.fiap.mekano.registry.domain.model.ClienteLogin;
import com.fiap.mekano.registry.domain.model.UsuarioEquipe;
import com.fiap.mekano.registry.domain.port.in.LoginConsultaServicePort;
import com.fiap.mekano.registry.rest.dto.ConsultaClienteRequest;
import com.fiap.mekano.registry.rest.dto.VerificacaoEquipeRequest;
import com.fiap.mekano.registry.rest.dto.VerificacaoEquipeResponse;
import com.fiap.mekano.registry.rest.exception.ProblemDetail;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import java.util.Optional;

/**
 * Rotas internas da funcao de login (API_CONTRACTS 4.12 e 4.13; CR-011, ADR-025).
 * Somente o perfil {@code service:auth}: o administrador nao herda.
 *
 * <p>O 404 e o 401 de negocio levam o cabecalho {@value #RESULTADO}. Sem ele, a
 * funcao de login trata a resposta como falha do Registry (503), e nao como senha
 * errada: token de servico recusado ou URL errada nao bloqueiam usuarios (RN-064).
 */
@Path("/internal/auth")
@RequestScoped
@RolesAllowed("service:auth")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@Tag(name = "Login interno", description = "Consultas da funcao de login (service:auth)")
public class AuthInternalResource {

    public static final String RESULTADO = "X-Mekano-Auth-Result";

    private final LoginConsultaServicePort service;

    @Inject
    public AuthInternalResource(LoginConsultaServicePort service) {
        this.service = service;
    }

    @POST
    @Path("/clientes/consulta")
    @Operation(summary = "Consultar cliente por CPF para o login")
    @APIResponse(responseCode = "200", description = "Cliente cadastrado (ativo ou nao)",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ClienteLogin.class)))
    @APIResponse(responseCode = "400", description = "CPF ausente")
    @APIResponse(responseCode = "401", description = "Token ausente ou invalido")
    @APIResponse(responseCode = "403", description = "Perfil diferente de service:auth")
    @APIResponse(responseCode = "404", description = "CPF sem cadastro")
    public Response consultarCliente(ConsultaClienteRequest request) {
        Optional<ClienteLogin> cliente = service.consultarCliente(request == null ? null : request.cpf());
        return cliente
                .map(encontrado -> Response.ok(encontrado).build())
                .orElseGet(() -> recusa(404, "Cliente nao encontrado", "not-found"));
    }

    @POST
    @Path("/equipe/verificacao")
    @Operation(summary = "Conferir usuario e senha da equipe")
    @APIResponse(responseCode = "200", description = "Credencial valida",
            content = @Content(mediaType = MediaType.APPLICATION_JSON,
                    schema = @Schema(implementation = VerificacaoEquipeResponse.class)))
    @APIResponse(responseCode = "400", description = "Usuario ou senha ausentes")
    @APIResponse(responseCode = "401", description = "Usuario inexistente, inativo ou senha errada")
    @APIResponse(responseCode = "403", description = "Perfil diferente de service:auth")
    public Response verificarEquipe(VerificacaoEquipeRequest request) {
        Optional<UsuarioEquipe> usuario = request == null
                ? service.verificarEquipe(null, null)
                : service.verificarEquipe(request.usuario(), request.senha());
        return usuario
                .map(valido -> Response.ok(new VerificacaoEquipeResponse(
                        valido.getId(), valido.getNome(), valido.getPerfil().getValor())).build())
                .orElseGet(() -> recusa(401, "Usuario ou senha invalidos", "invalid-credentials"));
    }

    private static Response recusa(int status, String detalhe, String resultado) {
        return Response.status(status)
                .header(RESULTADO, resultado)
                .type("application/problem+json")
                .entity(ProblemDetail.of(status, detalhe, null))
                .build();
    }
}
