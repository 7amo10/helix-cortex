package com.pulse.boundary;

import com.pulse.boundary.dto.PolyglotValidationRequest;
import com.pulse.boundary.dto.PolyglotValidationResponse;
import com.pulse.boundary.filter.Secured;
import com.pulse.control.PolyglotValidationService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponses;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

/**
 * REST boundary under {@code /api/v1/polyglot} providing sandboxed guest-language script
 * validation prior to rule submission.
 */
@Path("/polyglot")
@Tag(name = "polyglot", description = "Sandboxed Truffle guest-language validation")
@Secured
@ApplicationScoped
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class PolyglotResource {

    @Inject
    private PolyglotValidationService validationService;

    public PolyglotResource() {
    }

    public PolyglotResource(PolyglotValidationService validationService) {
        this.validationService = validationService;
    }

    @POST
    @Path("/validate")
    @RolesAllowed({"ENGINEER", "ADMIN"})
    @Operation(
            summary = "Validate a guest-language script snippet",
            description = "Evaluates a Python, JavaScript, or Ruby snippet inside a sandboxed Truffle context without host bindings"
    )
    @APIResponses({
            @APIResponse(responseCode = "200", description = "Script is valid and executed within sandbox/time limits"),
            @APIResponse(responseCode = "400", description = "Unsupported language or malformed validation request"),
            @APIResponse(responseCode = "408", description = "Script execution exceeded the configured timeout"),
            @APIResponse(responseCode = "422", description = "Sandbox capability violation or guest syntax/runtime error")
    })
    public Response validate(PolyglotValidationRequest request) {
        PolyglotValidationResponse response = validationService.validate(request);
        if (response.valid()) {
            return Response.ok(response).build();
        }
        if (response.timedOut()) {
            return Response.status(Response.Status.REQUEST_TIMEOUT).entity(response).build();
        }
        return Response.status(422).entity(response).build();
    }
}
