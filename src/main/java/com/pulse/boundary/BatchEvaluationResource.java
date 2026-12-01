package com.pulse.boundary;

import com.pulse.boundary.dto.BatchCapabilitiesResponse;
import com.pulse.boundary.dto.SIMDBatchRequest;
import com.pulse.boundary.dto.SIMDBatchResponse;
import com.pulse.boundary.filter.Secured;
import com.pulse.control.BatchEvaluationService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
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
 * REST boundary exposing SIMD hardware capability probing and vectorized batch rule evaluation
 * under {@code /api/v1/batch}.
 */
@Path("/batch")
@Tag(name = "batch", description = "SIMD-accelerated batch rule evaluation and hardware capabilities")
@Secured
@ApplicationScoped
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class BatchEvaluationResource {

    @Inject
    private BatchEvaluationService batchEvaluationService;

    public BatchEvaluationResource() {
    }

    public BatchEvaluationResource(BatchEvaluationService batchEvaluationService) {
        this.batchEvaluationService = batchEvaluationService;
    }

    @GET
    @Path("/capabilities")
    @RolesAllowed({"ENGINEER", "ADMIN", "VIEWER"})
    @Operation(
            summary = "Get worker SIMD capabilities",
            description = "Returns Panama Vector API SIMD support status, vector species metadata, lane count, and batch size configuration"
    )
    @APIResponses({
            @APIResponse(responseCode = "200", description = "Hardware SIMD capability metadata returned")
    })
    public Response getCapabilities() {
        BatchCapabilitiesResponse capabilities = batchEvaluationService.getCapabilities();
        return Response.ok(capabilities).build();
    }

    @POST
    @Path("/evaluate")
    @RolesAllowed({"ENGINEER", "ADMIN"})
    @Operation(
            summary = "Evaluate rule over a batch of contexts",
            description = "Executes batch rule evaluation via Helix BatchDispatcher, using SIMD vectorization when eligible or scalar fallback otherwise"
    )
    @APIResponses({
            @APIResponse(responseCode = "200", description = "Batch evaluation completed with boolean results and dispatch mode"),
            @APIResponse(responseCode = "400", description = "Invalid batch evaluation request"),
            @APIResponse(responseCode = "404", description = "Target compiled rule not found")
    })
    public Response evaluateBatch(SIMDBatchRequest request) {
        SIMDBatchResponse response = batchEvaluationService.evaluateBatch(request);
        return Response.ok(response).build();
    }
}
