package net.tfassbender.checklist.resource;

import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import net.tfassbender.checklist.dto.CheckListSummary;
import net.tfassbender.checklist.dto.CreateListRequest;
import net.tfassbender.checklist.dto.UpdateListRequest;
import net.tfassbender.checklist.model.CheckList;
import net.tfassbender.checklist.service.ListService;

import java.util.List;

@Path("/api/lists")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed("user")
public class ListResource {

    @Inject
    ListService listService;

    @Context
    SecurityContext securityContext;

    private String getUsername() {
        return securityContext.getUserPrincipal().getName();
    }

    @GET
    public List<CheckListSummary> getAllLists() {
        return listService.getAllLists(getUsername());
    }

    @POST
    public Response createList(CreateListRequest request) {
        CheckList list = listService.createList(getUsername(), request.name());
        return Response.status(Response.Status.CREATED).entity(list).build();
    }

    @GET
    @Path("/{id}")
    public CheckList getList(@PathParam("id") String id) {
        return listService.getList(getUsername(), id);
    }

    @PUT
    @Path("/{id}")
    public CheckList updateList(@PathParam("id") String id, UpdateListRequest request) {
        return listService.updateList(getUsername(), id, request.name(), request.notes());
    }

    @DELETE
    @Path("/{id}")
    public void deleteList(@PathParam("id") String id) {
        listService.deleteList(getUsername(), id);
    }

    @POST
    @Path("/{id}/reset")
    public CheckList resetList(@PathParam("id") String id) {
        return listService.resetList(getUsername(), id);
    }

    @PUT
    @Path("/{id}/activate")
    public CheckList activateList(@PathParam("id") String id) {
        return listService.activateList(getUsername(), id);
    }

    @PUT
    @Path("/{id}/deactivate")
    public CheckList deactivateList(@PathParam("id") String id) {
        return listService.deactivateList(getUsername(), id);
    }
}
