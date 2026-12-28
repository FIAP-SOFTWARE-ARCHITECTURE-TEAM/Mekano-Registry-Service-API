package com.fiap.mekano.registry.rest.api;

import com.fiap.mekano.registry.domain.exception.Messages;
import com.fiap.mekano.registry.domain.model.UsuarioEquipe;
import com.fiap.mekano.registry.domain.port.in.CreateUsuarioEquipeCommand;
import com.fiap.mekano.registry.domain.port.in.UsuarioEquipeServicePort;
import com.fiap.mekano.registry.rest.dto.CreateUsuarioEquipeRequest;
import com.fiap.mekano.registry.rest.dto.UsuarioEquipeResponse;
import com.fiap.mekano.registry.rest.exception.ProblemDetail;
import com.fiap.mekano.registry.rest.security.Perfis;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;


/**
 * Cadastro de usuarios da equipe pelo administrador (RN-063, CR-008). Rota e
 * campos PROPOSTOS ({@code POST /usuarios-equipe}). Troca de senha, edicao,
 * inativacao e listagem nao tem decisao (ARCHITECTURE 9.2 item 18). O primeiro
 * administrador nasce do seed (V9), nao passa por aqui.
 */
@Path("/usuarios-equipe")
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
@Tag(name = "Usuarios da equipe", description = "Cadastro da equipe pelo administrador (proposto)")
public class UsuarioEquipeResource {

    private final UsuarioEquipeServicePort usuarioEquipeService;

    @Inject
    public UsuarioEquipeResource(UsuarioEquipeServicePort usuarioEquipeService) {
        this.usuarioEquipeService = usuarioEquipeService;
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Operation(summary = "Cadastrar usuario da equipe (proposto)",
            description = "Somente o perfil administrador. A senha e guardada so como hash e nunca e devolvida.")
    @APIResponse(responseCode = "201", description = "Usuario criado e ativo",
            content = @Content(mediaType = MediaType.APPLICATION_JSON,
                    schema = @Schema(implementation = UsuarioEquipeResponse.class)))
    @APIResponse(responseCode = "400", description = "Dados invalidos (ERR-018, proposto)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @APIResponse(responseCode = "401", description = "Token ausente ou invalido (ERR-070)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @APIResponse(responseCode = "403", description = "Nao e administrador (ERR-081, proposto)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @APIResponse(responseCode = "409", description = "Usuario ja existe entre os ativos (ERR-080, proposto)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public Response create(CreateUsuarioEquipeRequest request, @Context SecurityContext securityContext) {
        String administrador = Perfis.exigir(securityContext, Perfis.ADMINISTRADOR,
                Messages.get("usuario.equipe.forbidden"));

        CreateUsuarioEquipeCommand command = request == null
                ? new CreateUsuarioEquipeCommand(null, null, null, null, administrador)
                : new CreateUsuarioEquipeCommand(
                        request.getUsuario(), request.getNome(), request.getSenha(), request.getPerfil(), administrador);

        UsuarioEquipe criado = usuarioEquipeService.execute(command);

        UsuarioEquipeResponse response = new UsuarioEquipeResponse(
                criado.getId(), criado.getUsuario(), criado.getNome(), criado.getPerfil().getValor(), criado.getIsActive());
        return Response.status(Response.Status.CREATED).entity(response).build();
    }
}
