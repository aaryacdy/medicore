package com.medicore.controller;

import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medicore.dto.common.PageResponse;
import com.medicore.dto.patient.PatientRequest;
import com.medicore.exception.BusinessRuleException;
import com.medicore.exception.ResourceNotFoundException;
import com.medicore.service.PatientService;
import com.medicore.support.TestData;
import com.medicore.support.WebMvcSecurityTestConfig;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Web-layer tests: HTTP status codes, JSON shape, validation and role rules.
 * The service is mocked – we are testing the controller + security, not business logic.
 */
@WebMvcTest(PatientController.class)
@Import(WebMvcSecurityTestConfig.class)
class PatientControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PatientService patientService;

    /** A fake, already-verified JWT for the given role (no real token needed in tests). */
    private static JwtRequestPostProcessor as(String role) {
        return jwt().jwt(token -> token.subject(role.toLowerCase() + "@medicore.example").claim("uid", 1L))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private static final String VALID_PATIENT_JSON = """
            {
              "firstName": "Olivia", "lastName": "Bennett", "dateOfBirth": "1990-04-12",
              "gender": "FEMALE", "email": "olivia.bennett@example.com", "phone": "07700 900001"
            }
            """;

    @Test
    @DisplayName("GET /api/patients without a token → 401 with JSON error body")
    void listRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/patients"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/patients"));
    }

    @Test
    @DisplayName("GET /api/patients as RECEPTIONIST → 200 with a page of patients")
    void receptionistCanList() throws Exception {
        when(patientService.search(isNull(), isNull(), eq(0), eq(10), isNull()))
                .thenReturn(new PageResponse<>(List.of(TestData.patientResponse(1)), 0, 10, 1, 1, true, true));

        mockMvc.perform(get("/api/patients").with(as("RECEPTIONIST")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].patientNumber").value("MCP-000001"))
                .andExpect(jsonPath("$.content[0].fullName").value("Olivia Bennett"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    @DisplayName("GET /api/patients as PATIENT → 403 (patients cannot browse other patients)")
    void patientCannotList() throws Exception {
        mockMvc.perform(get("/api/patients").with(as("PATIENT")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        verify(patientService, never()).search(any(), any(), anyInt(), anyInt(), any());
    }

    @Test
    @DisplayName("POST invalid body → 400 listing every invalid field")
    void createValidatesBody() throws Exception {
        String invalid = """
                { "firstName": "", "lastName": "Bennett", "dateOfBirth": "2999-01-01",
                  "gender": "FEMALE", "email": "not-an-email", "phone": "abc" }
                """;

        mockMvc.perform(post("/api/patients").with(as("RECEPTIONIST"))
                        .contentType(MediaType.APPLICATION_JSON).content(invalid))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("firstName")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("dateOfBirth")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("email")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("phone")));
    }

    @Test
    @DisplayName("POST valid body as RECEPTIONIST → 201 Created with Location header")
    void createReturns201() throws Exception {
        when(patientService.create(any(PatientRequest.class))).thenReturn(TestData.patientResponse(42));

        mockMvc.perform(post("/api/patients").with(as("RECEPTIONIST"))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_PATIENT_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/api/patients/42")))
                .andExpect(jsonPath("$.id").value(42));
    }

    @Test
    @DisplayName("POST as DOCTOR → 403 (doctors can view but not register patients)")
    void doctorCannotCreate() throws Exception {
        mockMvc.perform(post("/api/patients").with(as("DOCTOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_PATIENT_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("DELETE as RECEPTIONIST → 403; only ADMIN may delete")
    void receptionistCannotDelete() throws Exception {
        mockMvc.perform(delete("/api/patients/1").with(as("RECEPTIONIST")))
                .andExpect(status().isForbidden());
        verify(patientService, never()).delete(any());
    }

    @Test
    @DisplayName("DELETE as ADMIN when upcoming appointments exist → 400 with the safeguard message")
    void deleteSafeguardMessage() throws Exception {
        doThrow(new BusinessRuleException("This patient has upcoming scheduled appointments."))
                .when(patientService).delete(1L);

        mockMvc.perform(delete("/api/patients/1").with(as("ADMIN")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("This patient has upcoming scheduled appointments."));
    }

    @Test
    @DisplayName("DELETE as ADMIN → 204 No Content")
    void adminDeletes() throws Exception {
        mockMvc.perform(delete("/api/patients/1").with(as("ADMIN")))
                .andExpect(status().isNoContent());
        verify(patientService).delete(1L);
    }

    @Test
    @DisplayName("GET unknown id → 404 with message")
    void unknownPatientReturns404() throws Exception {
        when(patientService.findById(999L)).thenThrow(new ResourceNotFoundException("Patient", 999L));

        mockMvc.perform(get("/api/patients/999").with(as("DOCTOR")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Patient with id 999 was not found"));
    }

    @Test
    @DisplayName("GET /api/patients/abc (wrong type) → 400 instead of a 500")
    void wrongIdTypeReturns400() throws Exception {
        mockMvc.perform(get("/api/patients/abc").with(as("ADMIN")))
                .andExpect(status().isBadRequest());
    }
}
