package net.tfassbender.checklist.resource;

import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import net.tfassbender.checklist.dto.CreateItemRequest;
import net.tfassbender.checklist.dto.ReorderItemsRequest;
import net.tfassbender.checklist.dto.UpdateItemRequest;
import net.tfassbender.checklist.model.CheckList;
import net.tfassbender.checklist.model.CheckListItem;
import net.tfassbender.checklist.service.ListService;

@Path("/api/lists/{listId}/items")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed("user")
public class ItemResource {

    @Inject
    ListService listService;

    @Context
    SecurityContext securityContext;

    private String getUsername() {
        return securityContext.getUserPrincipal().getName();
    }

    @POST
    public Response addItem(@PathParam("listId") String listId, CreateItemRequest request) {
        CheckListItem item = listService.addItem(getUsername(), listId, request.description());
        return Response.status(Response.Status.CREATED).entity(item).build();
    }

    @PUT
    @Path("/{itemId}")
    public CheckListItem updateItem(@PathParam("listId") String listId,
                                    @PathParam("itemId") String itemId,
                                    UpdateItemRequest request) {
        return listService.updateItem(getUsername(), listId, itemId, request.description(), request.checked());
    }

    @DELETE
    @Path("/{itemId}")
    public void deleteItem(@PathParam("listId") String listId, @PathParam("itemId") String itemId) {
        listService.deleteItem(getUsername(), listId, itemId);
    }

    @PUT
    @Path("/reorder")
    public CheckList reorderItems(@PathParam("listId") String listId, ReorderItemsRequest request) {
        return listService.reorderItems(getUsername(), listId, request.itemIds());
    }
}
