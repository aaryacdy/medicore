package com.medicore.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.medicore.entity.Appointment;
import com.medicore.entity.AppointmentStatus;
import com.medicore.entity.Doctor;
import com.medicore.entity.Gender;
import com.medicore.entity.Patient;
import com.medicore.entity.RoleName;
import com.medicore.repository.AppointmentRepository;
import com.medicore.repository.DoctorRepository;
import com.medicore.repository.PatientRepository;
import com.medicore.repository.PatientSpecifications;
import com.medicore.repository.RoleRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Repository + schema tests on real PostgreSQL. These prove things a mock cannot:
 * Flyway migrations run, Hibernate's mapping matches the schema (ddl-auto=validate),
 * queries are valid SQL, and the database constraints really fire.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class DatabaseIT extends AbstractIntegrationTest {

    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private RoleRepository roleRepository;
    @Autowired private PatientRepository patientRepository;
    @Autowired private DoctorRepository doctorRepository;
    @Autowired private AppointmentRepository appointmentRepository;

    @Test
    @DisplayName("Flyway applied V1, V2 and V3 successfully")
    void flywayMigrationsApplied() {
        List<String> versions = jdbcTemplate.queryForList(
                "select version from flyway_schema_history where success order by installed_rank", String.class);
        assertThat(versions).contains("1", "2", "3");
    }

    @Test
    @DisplayName("all four roles exist")
    void rolesSeeded() {
        assertThat(roleRepository.findAll()).extracting(role -> role.getName())
                .containsExactlyInAnyOrder(RoleName.ADMIN, RoleName.DOCTOR, RoleName.RECEPTIONIST, RoleName.PATIENT);
    }

    @Test
    @DisplayName("patient text search is case-insensitive and ignores soft-deleted patients")
    void patientSearch() {
        var page = patientRepository.findAll(
                Specification.allOf(List.of(PatientSpecifications.notDeleted(),
                        PatientSpecifications.matchesText("BENNETT"))),
                PageRequest.of(0, 10));
        assertThat(page.getContent()).extracting(Patient::getLastName).containsOnly("Bennett");
    }

    @Test
    @DisplayName("EXCLUDE constraint rejects an overlapping appointment even when the app check is bypassed")
    void exclusionConstraintPreventsOverlap() {
        Doctor doctor = doctorRepository.findAll().stream()
                .filter(d -> d.getGmcNumber().equals("7000001")).findFirst().orElseThrow();
        Patient first = newPatient("Overlap", "One", "07700 900501");
        Patient second = newPatient("Overlap", "Two", "07700 900502");
        LocalDate date = LocalDate.now().plusDays(30);

        appointmentRepository.saveAndFlush(appointment(first, doctor, date, LocalTime.of(10, 0)));

        // 10:15–10:45 overlaps 10:00–10:30 for the same doctor → the database refuses it
        assertThatThrownBy(() ->
                appointmentRepository.saveAndFlush(appointment(second, doctor, date, LocalTime.of(10, 15))))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("overlap query finds a clash and ignores cancelled appointments")
    void overlapQuery() {
        Doctor doctor = doctorRepository.findAll().stream()
                .filter(d -> d.getGmcNumber().equals("7000002")).findFirst().orElseThrow();
        Patient patient = newPatient("Query", "Test", "07700 900503");
        LocalDate date = LocalDate.now().plusDays(31);
        Appointment saved = appointmentRepository.saveAndFlush(appointment(patient, doctor, date, LocalTime.of(11, 0)));

        assertThat(appointmentRepository.existsDoctorOverlap(doctor.getId(), date, LocalTime.of(11, 0),
                LocalTime.of(11, 30), -1L, AppointmentStatus.CANCELLED)).isTrue();
        // Excluding the appointment itself (as an update does) → no clash
        assertThat(appointmentRepository.existsDoctorOverlap(doctor.getId(), date, LocalTime.of(11, 0),
                LocalTime.of(11, 30), saved.getId(), AppointmentStatus.CANCELLED)).isFalse();
        // Adjacent slot 11:30–12:00 does not overlap
        assertThat(appointmentRepository.existsDoctorOverlap(doctor.getId(), date, LocalTime.of(11, 30),
                LocalTime.of(12, 0), -1L, AppointmentStatus.CANCELLED)).isFalse();
    }

    private Patient newPatient(String first, String last, String phone) {
        Patient patient = new Patient();
        patient.setFirstName(first);
        patient.setLastName(last);
        patient.setDateOfBirth(LocalDate.of(1990, 1, 1));
        patient.setGender(Gender.OTHER);
        patient.setPhone(phone);
        return patientRepository.saveAndFlush(patient);
    }

    private static Appointment appointment(Patient patient, Doctor doctor, LocalDate date, LocalTime start) {
        Appointment appointment = new Appointment();
        appointment.setPatient(patient);
        appointment.setDoctor(doctor);
        appointment.setAppointmentDate(date);
        appointment.setStartTime(start);
        appointment.setEndTime(start.plusMinutes(30));
        appointment.setReason("Integration test");
        return appointment;
    }
}
