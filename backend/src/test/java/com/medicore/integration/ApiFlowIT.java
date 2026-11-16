package com.medicore.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medicore.repository.DoctorRepository;
import com.medicore.repository.PatientRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * End-to-end through the REAL security filter chain, real JWTs, real services and PostgreSQL.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ApiFlowIT extends AbstractIntegrationTest {

    private static final Pattern TOKEN = Pattern.compile("\"accessToken\"\\s*:\\s*\"([^\"]+)\"");

    @Autowired private MockMvc mockMvc;
    @Autowired private DoctorRepository doctorRepository;
    @Autowired private PatientRepository patientRepository;

    private String login(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + DEMO_PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        Matcher matcher = TOKEN.matcher(result.getResponse().getContentAsString());
        assertThat(matcher.find()).as("login response contains a token").isTrue();
        return "Bearer " + matcher.group(1);
    }

    private Long doctorId(String gmc) {
        return doctorRepository.findAll().stream().filter(d -> d.getGmcNumber().equals(gmc))
                .findFirst().orElseThrow().getId();
    }

    private Long patientIdByPhone(String phone) {
        return patientRepository.findAll().stream().filter(p -> p.getPhone().equals(phone))
                .findFirst().orElseThrow().getId();
    }

    @Test
    @DisplayName("demo admin logs in, calls /me and reads the dashboard")
    void adminLoginAndDashboard() throws Exception {
        String token = login("admin@medicore.example");

        mockMvc.perform(get("/api/auth/me").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0]").value("ADMIN"));

        mockMvc.perform(get("/api/dashboard/statistics").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalDoctors").value(5))
                .andExpect(jsonPath("$.appointmentsLast7Days.length()").value(7));
    }

    @Test
    @DisplayName("wrong password → 401")
    void wrongPassword() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@medicore.example\",\"password\":\"Wrong123!\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("PATIENT token: patient list forbidden, own appointments only")
    void patientRoleIsRestricted() throws Exception {
        String token = login("olivia.bennett@example.com");

        mockMvc.perform(get("/api/patients").header("Authorization", token))
                .andExpect(status().isForbidden());

        Long oliviaId = patientIdByPhone("07700 900001");
        MvcResult result = mockMvc.perform(get("/api/appointments?size=100").header("Authorization", token))
                .andExpect(status().isOk())
                .andReturn();
        // Every returned appointment belongs to Olivia, even though we did not filter by patientId
        String body = result.getResponse().getContentAsString();
        assertThat(body).contains("\"patientId\":" + oliviaId);
        assertThat(body).doesNotContain("Mohammed Hussain");
    }

    @Test
    @DisplayName("DOCTOR cannot delete a patient (403) – backend enforces it regardless of the UI")
    void doctorCannotDeletePatient() throws Exception {
        String token = login("dr.patel@medicore.example");
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/api/patients/" + patientIdByPhone("07700 900002")).header("Authorization", token))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("booking the same slot twice → first 201, second 409")
    void sequentialDoubleBooking() throws Exception {
        String token = login("reception@medicore.example");
        String date = LocalDate.now().plusDays(40).toString();
        String body = bookingJson(patientIdByPhone("07700 900004"), doctorId("7000001"), date, "08:00");
        String sameSlotOtherPatient = bookingJson(patientIdByPhone("07700 900005"), doctorId("7000001"), date, "08:00");

        mockMvc.perform(post("/api/appointments").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.endTime").value(org.hamcrest.Matchers.startsWith("08:30")));

        mockMvc.perform(post("/api/appointments").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(sameSlotOtherPatient))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("two simultaneous bookings for the same slot → exactly one succeeds (concurrency safety)")
    void concurrentDoubleBooking() throws Exception {
        String token = login("reception@medicore.example");
        String date = LocalDate.now().plusDays(41).toString();
        Long doctor = doctorId("7000002");
        List<String> bodies = List.of(
                bookingJson(patientIdByPhone("07700 900006"), doctor, date, "09:00"),
                bookingJson(patientIdByPhone("07700 900007"), doctor, date, "09:00"));

        CountDownLatch startSignal = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        List<Future<Integer>> results = new ArrayList<>();
        for (String body : bodies) {
            Callable<Integer> attempt = () -> {
                startSignal.await(); // both threads fire at the same moment
                return mockMvc.perform(post("/api/appointments").header("Authorization", token)
                                .contentType(MediaType.APPLICATION_JSON).content(body))
                        .andReturn().getResponse().getStatus();
            };
            results.add(pool.submit(attempt));
        }
        startSignal.countDown();
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> result : results) {
            statuses.add(result.get());
        }
        pool.shutdown();

        assertThat(statuses).containsExactlyInAnyOrder(201, 409);
    }

    private static String bookingJson(Long patientId, Long doctorId, String date, String time) {
        return """
                { "patientId": %d, "doctorId": %d, "appointmentDate": "%s", "startTime": "%s",
                  "reason": "Integration test booking" }
                """.formatted(patientId, doctorId, date, time);
    }
}
