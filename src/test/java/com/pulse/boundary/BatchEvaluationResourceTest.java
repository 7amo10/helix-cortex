package com.pulse.boundary;

import com.pulse.boundary.dto.BatchCapabilitiesResponse;
import com.pulse.boundary.dto.SIMDBatchRequest;
import com.pulse.boundary.dto.SIMDBatchResponse;
import com.pulse.control.BatchEvaluationService;
import jakarta.persistence.EntityNotFoundException;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BatchEvaluationResourceTest {

    @Mock
    private BatchEvaluationService batchEvaluationService;

    private BatchEvaluationResource resource;

    @BeforeEach
    void setUp() {
        resource = new BatchEvaluationResource(batchEvaluationService);
    }

    @Test
    @DisplayName("GET /batch/capabilities returns 200 OK with SIMD hardware capabilities")
    void testGetCapabilitiesReturns200() {
        BatchCapabilitiesResponse expected = new BatchCapabilitiesResponse(
                true, "DoubleVector[4 lanes / 256-bit]", 4, 200);
        when(batchEvaluationService.getCapabilities()).thenReturn(expected);

        Response response = resource.getCapabilities();

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getEntity()).isEqualTo(expected);
        verify(batchEvaluationService).getCapabilities();
    }

    @Test
    @DisplayName("POST /batch/evaluate returns 200 OK with SIMDBatchResponse")
    void testEvaluateBatchReturns200() {
        SIMDBatchRequest request = new SIMDBatchRequest(
                "FraudRule",
                "1.0.0",
                List.of(Map.of("amount", 1500.0), Map.of("amount", 50.0))
        );
        SIMDBatchResponse expected = new SIMDBatchResponse(
                new boolean[]{true, false}, 8_400L, "simd");
        when(batchEvaluationService.evaluateBatch(any(SIMDBatchRequest.class))).thenReturn(expected);

        Response response = resource.evaluateBatch(request);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getEntity()).isEqualTo(expected);
        verify(batchEvaluationService).evaluateBatch(request);
    }

    @Test
    @DisplayName("POST /batch/evaluate propagates EntityNotFoundException and IllegalArgumentException to GlobalExceptionMapper")
    void testEvaluateBatchPropagatesExceptions() {
        SIMDBatchRequest missingRule = new SIMDBatchRequest("Missing", "1.0.0", List.of(Map.of("a", 1)));
        when(batchEvaluationService.evaluateBatch(missingRule))
                .thenThrow(new EntityNotFoundException("CompiledRule not found"));

        assertThatThrownBy(() -> resource.evaluateBatch(missingRule))
                .isInstanceOf(EntityNotFoundException.class);

        when(batchEvaluationService.evaluateBatch(null))
                .thenThrow(new IllegalArgumentException("SIMDBatchRequest cannot be null"));

        assertThatThrownBy(() -> resource.evaluateBatch(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
