package com.pulse.boundary;

import com.pulse.boundary.dto.PolyglotValidationRequest;
import com.pulse.boundary.dto.PolyglotValidationResponse;
import com.pulse.control.PolyglotValidationService;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PolyglotResourceTest {

    @Mock
    private PolyglotValidationService validationService;

    private PolyglotResource resource;

    @BeforeEach
    void setUp() {
        resource = new PolyglotResource(validationService);
    }

    @Test
    @DisplayName("POST /polyglot/validate returns 200 OK for valid script")
    void testValidateReturns200() {
        PolyglotValidationRequest req = new PolyglotValidationRequest("python", "1 + 2", 1000L);
        PolyglotValidationResponse expected = new PolyglotValidationResponse(true, "Integer", null, false);
        when(validationService.validate(req)).thenReturn(expected);

        Response response = resource.validate(req);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getEntity()).isEqualTo(expected);
    }

    @Test
    @DisplayName("POST /polyglot/validate returns 422 Unprocessable Entity on sandbox violation")
    void testValidateReturns422OnSandboxViolation() {
        PolyglotValidationRequest req = new PolyglotValidationRequest("python", "import os", 1000L);
        PolyglotValidationResponse expected = new PolyglotValidationResponse(
                false, null, "Prohibited operation 'import os' rejected by python sandbox policy", false);
        when(validationService.validate(req)).thenReturn(expected);

        Response response = resource.validate(req);

        assertThat(response.getStatus()).isEqualTo(422);
        assertThat(response.getEntity()).isEqualTo(expected);
    }

    @Test
    @DisplayName("POST /polyglot/validate returns 408 Request Timeout when execution times out")
    void testValidateReturns408OnTimeout() {
        PolyglotValidationRequest req = new PolyglotValidationRequest("js", "while (true) {}", 50L);
        PolyglotValidationResponse expected = new PolyglotValidationResponse(
                false, null, "Polyglot execution exceeded CPU/statement limit", true);
        when(validationService.validate(req)).thenReturn(expected);

        Response response = resource.validate(req);

        assertThat(response.getStatus()).isEqualTo(408);
        assertThat(response.getEntity()).isEqualTo(expected);
    }

    @Test
    @DisplayName("POST /polyglot/validate propagates IllegalArgumentException (HTTP 400) for unsupported language")
    void testValidatePropagates400ForUnsupportedLanguage() {
        PolyglotValidationRequest req = new PolyglotValidationRequest("perl", "print 1;", 500L);
        when(validationService.validate(req))
                .thenThrow(new IllegalArgumentException("Unsupported polyglot guest language: perl"));

        assertThatThrownBy(() -> resource.validate(req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported polyglot guest language");
    }
}
