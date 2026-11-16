package com.medicore.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medicore.dto.appointment.AppointmentRequest;
import com.medicore.dto.appointment.AppointmentResponse;
import com.medicore.dto.appointment.StatusUpdateRequest;
import com.medicore.entity.AppointmentStatus;
import com.medicore.exception.ConflictException;
import com.medicore.service.AppointmentService;
import com.medicore.support.WebMvcSecurityTestConfig;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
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

@WebMvcTest(AppointmentController.class)
@Import(WebMvcSecurityTestConfig.class)
class AppointmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AppointmentService appointmentService;

    private static JwtRequestPostProcessor as(String role) {
        return jwt().jwt(token -> token.claim("uid", 2L)).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private static final String BOOKING_JSON = """
            { "patientId": 1, "doctorId": 1, "appointmentDate": "2026-11-20",
              "startTime": "09:30", "reason": "Annual health check" }
            """;

    private static AppointmentResponse sampleResponse() {
        return new AppointmentResponse(10L, 1L, "Olivia Bennett", 1L, "Dr Anika Patel", "General Practice",
                LocalDate.of(2026, 11, 20), LocalTime.of(9, 30), LocalTime.of(10, 0), AppointmentStatus.SCHEDULED,
                "Annual health check", null, null, Instant.now(), Instant.now());
    }

    @Test
    @DisplayName("POST as RECEPTIONIST → 201 and the server-calculated end time")
    void bookingReturns201() throws Exception {
        when(appointmentService.create(any(AppointmentRequest.class))).thenReturn(sampleResponse());

        mockMvc.perform(post("/api/appointments").with(as("RECEPTIONIST"))
                        .contentType(MediaType.APPLICATION_JSON).content(BOOKING_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.endTime").value(org.hamcrest.Matchers.startsWith("10:00")))
                .andExpect(jsonPath("$.status").value("SCHEDULED"));
    }

    @Test
    @DisplayName("POST when the slot is taken → 409 Conflict with a readable message")
    void doubleBookingReturns409() throws Exception {
        when(appointmentService.create(any(AppointmentRequest.class)))
                .thenThrow(new ConflictException("Dr Anika Patel already has an appointment at that time"));

        mockMvc.perform(post("/api/appointments").with(as("RECEPTIONIST"))
                        .contentType(MediaType.APPLICATION_JSON).content(BOOKING_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Dr Anika Patel already has an appointment at that time"));
    }

    @Test
    @DisplayName("POST as PATIENT → 403 (booking is done by staff)")
    void patientCannotBook() throws Exception {
        mockMvc.perform(post("/api/appointments").with(as("PATIENT"))
                        .contentType(MediaType.APPLICATION_JSON).content(BOOKING_JSON))
                .andExpect(status().isForbidden());
        verify(appointmentService, never()).create(any());
    }

    @Test
    @DisplayName("POST with a missing reason → 400 validation error on 'reason'")
    void bookingRequiresReason() throws Exception {
        String noReason = """
                { "patientId": 1, "doctorId": 1, "appointmentDate": "2026-11-20", "startTime": "09:30" }
                """;
        mockMvc.perform(post("/api/appointments").with(as("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content(noReason))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("reason"));
    }

    @Test
    @DisplayName("PATCH status with an unknown enum value → 400 malformed request")
    void unknownStatusValueReturns400() throws Exception {
        mockMvc.perform(patch("/api/appointments/10/status").with(as("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"FINISHED\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("PATCH status CANCELLED → 200 (role/ownership checks happen in the service)")
    void cancelReturns200() throws Exception {
        when(appointmentService.updateStatus(eq(10L), any(StatusUpdateRequest.class))).thenReturn(sampleResponse());

        mockMvc.perform(patch("/api/appointments/10/status").with(as("PATIENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\",\"cancellationReason\":\"Feeling better\"}"))
                .andExpect(status().isOk());
    }
}
