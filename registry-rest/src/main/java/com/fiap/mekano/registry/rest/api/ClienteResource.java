package com.fiap.mekano.registry.rest.api;

import com.fiap.mekano.registry.domain.exception.Messages;
import com.fiap.mekano.registry.domain.model.Cliente;
import com.fiap.mekano.registry.domain.port.in.ClienteServicePort;
import com.fiap.mekano.registry.domain.port.in.CorrigirDocumentoCommand;
import com.fiap.mekano.registry.domain.port.in.CreateClienteCommand;
import com.fiap.mekano.registry.domain.port.in.UpdateClienteCommand;
import com.fiap.mekano.registry.rest.dto.ClientePageResponse;
import com.fiap.mekano.registry.rest.dto.ClienteResponse;
import com.fiap.mekano.registry.rest.dto.CorrigirDocumentoRequest;
import com.fiap.mekano.registry.rest.dto.CreateClienteRequest;
import com.fiap.mekano.registry.rest.dto.UpdateClienteRequest;
import com.fiap.mekano.registry.rest.exception.ProblemDetail;
import com.fiap.mekano.registry.rest.mapper.ClienteDtoMapper;
import com.fiap.mekano.registry.rest.security.Perfis;
import jakarta.enterprise.context.RequestScoped;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.core.UriInfo;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import java.net.URI;
import java.util.List;
import java.util.UUID;

/**
 * Endpoints de clientes. Transacoes ficam na camada de aplicacao.
 */
@Path("/clientes")
@RequestScoped
@Produces(MediaType.APPLICATION_JSON)
@Tag(name = "Clientes", description = "Gerenciamento de clientes")
public class ClienteResource {

    private final ClienteServicePort clienteService;
    private final ClienteDtoMapper clienteDtoMapper;

    @Inject
    public ClienteResource(ClienteServicePort clienteService, ClienteDtoMapper clienteDtoMapper) {
        this.clienteService = clienteService;
        this.clienteDtoMapper = clienteDtoMapper;
    }

    @RolesAllowed({"recepcionista", "administrador"})
    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Operation(summary = "Cadastrar cliente", description = "Cadastra um novo cliente no sistema.")
    @APIResponse(responseCode = "201", description = "Cliente criado",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ClienteResponse.class)))
    @APIResponse(responseCode = "400", description = "Dados invalidos",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @APIResponse(responseCode = "409", description = "CPF ja cadastrado",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public Response create(@Valid CreateClienteRequest request, @Context UriInfo uriInfo) {
        CreateClienteCommand command = clienteDtoMapper.toCommand(request);
        Cliente cliente = clienteService.execute(command);
        ClienteResponse response = clienteDtoMapper.toResponse(cliente);

        URI location = uriInfo.getAbsolutePathBuilder()
                .path(response.uuid().toString())
                .build();

        return Response.created(location).entity(response).build();
    }

    @RolesAllowed({"recepcionista", "administrador", "service:os", "service:billing"})
    @GET
    @Operation(summary = "Listar clientes", description = "Lista clientes com paginacao e filtros.")
    @APIResponse(responseCode = "200", description = "Lista paginada de clientes",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ClientePageResponse.class)))
    public Response listAll(
            @QueryParam("page") @DefaultValue("0") int page,
            @QueryParam("size") @DefaultValue("20") int size,
            @QueryParam("sort") @DefaultValue("nome,asc") String sort,
            @QueryParam("nome") String nome,
            @QueryParam("isActive") Boolean isActive) {

        int normalizedPage = Pagination.page(page);
        int normalizedSize = Pagination.size(size);

        List<ClienteResponse> content = clienteService
                .findAll(normalizedPage, normalizedSize, sort, nome, isActive)
                .stream()
                .map(clienteDtoMapper::toResponse)
                .toList();

        long totalElements = clienteService.countAll(nome, isActive);

        ClientePageResponse response = new ClientePageResponse(
                content,
                normalizedPage,
                normalizedSize,
                totalElements,
                Pagination.totalPages(totalElements, normalizedSize));

        return Response.ok(response).build();
    }

    @RolesAllowed({"recepcionista", "administrador", "service:os", "service:billing"})
    @GET
    @Path("/{uuid}")
    @Operation(summary = "Buscar cliente por UUID", description = "Retorna os dados de um cliente especifico.")
    @APIResponse(responseCode = "200", description = "Cliente encontrado",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ClienteResponse.class)))
    @APIResponse(responseCode = "404", description = "Cliente nao encontrado",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public Response findById(@PathParam("uuid") UUID uuid) {
        Cliente cliente = clienteService.findById(uuid);
        return Response.ok(clienteDtoMapper.toResponse(cliente)).build();
    }

    @RolesAllowed({"recepcionista", "administrador"})
    @PUT
    @Path("/{uuid}")
    @Consumes(MediaType.APPLICATION_JSON)
    @Operation(summary = "Atualizar cliente", description = "Atualiza os dados cadastrais de um cliente. CPF e imutavel.")
    @APIResponse(responseCode = "200", description = "Cliente atualizado",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ClienteResponse.class)))
    @APIResponse(responseCode = "400", description = "Dados invalidos",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @APIResponse(responseCode = "404", description = "Cliente nao encontrado",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public Response update(@PathParam("uuid") UUID uuid, @Valid UpdateClienteRequest request) {
        UpdateClienteCommand command = clienteDtoMapper.toCommand(request);
        Cliente cliente = clienteService.update(uuid, command);
        return Response.ok(clienteDtoMapper.toResponse(cliente)).build();
    }

    @RolesAllowed({"administrador"})
    @DELETE
    @Path("/{uuid}")
    @Operation(summary = "Desativar cliente", description = "Executa soft delete do cliente (isActive=false).")
    @APIResponse(responseCode = "204", description = "Cliente desativado")
    @APIResponse(responseCode = "409", description = "Ha OS que nao esta Entregue nem Cancelada (RN-031)",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @APIResponse(responseCode = "503", description = "OS ou login de servico indisponivel; nada foi excluido",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @APIResponse(responseCode = "404", description = "Cliente nao encontrado",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public Response delete(@PathParam("uuid") UUID uuid) {
        clienteService.delete(uuid);
        return Response.noContent().build();
    }

    @RolesAllowed({"administrador"})
    @PATCH
    @Path("/{uuid}/reativar")
    @Operation(summary = "Reativar cliente", description = "Reativa um cliente previamente desativado.")
    @APIResponse(responseCode = "204", description = "Cliente reativado")
    @APIResponse(responseCode = "404", description = "Cliente nao encontrado",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @APIResponse(responseCode = "409", description = "CPF ja utilizado por outro cliente ativo",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public Response reactivate(@PathParam("uuid") UUID uuid) {
        clienteService.reactivate(uuid);
        return Response.noContent().build();
    }

    @PATCH
    @Path("/{uuid}/documento")
    @Consumes(MediaType.APPLICATION_JSON)
    @Operation(summary = "Corrigir CPF do cliente",
            description = "Correcao administrativa do CPF (RN-034, RN-058). Somente administrador; grava auditoria.")
    @APIResponse(responseCode = "200", description = "CPF corrigido",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = ClienteResponse.class)))
    @APIResponse(responseCode = "400", description = "CPF invalido (ERR-006)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @APIResponse(responseCode = "401", description = "Token ausente ou invalido (ERR-070)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @APIResponse(responseCode = "403", description = "Nao e administrador (ERR-074)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @APIResponse(responseCode = "404", description = "Cliente nao encontrado",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @APIResponse(responseCode = "409", description = "CPF ja pertence a outro cliente ativo (ERR-050)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public Response corrigirDocumento(@PathParam("uuid") UUID uuid,
                                      CorrigirDocumentoRequest request,
                                      @Context SecurityContext securityContext) {
        String administrador = Perfis.exigir(securityContext, Perfis.ADMINISTRADOR,
                Messages.get("cliente.documento.forbidden"));
        Cliente cliente = clienteService.corrigirDocumento(uuid,
                new CorrigirDocumentoCommand(request == null ? null : request.getValorNovo(), administrador));
        return Response.ok(clienteDtoMapper.toResponse(cliente)).build();
    }
}
