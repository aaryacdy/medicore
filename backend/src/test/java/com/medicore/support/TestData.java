package com.medicore.support;

import com.medicore.dto.patient.PatientResponse;
import com.medicore.entity.Appointment;
import com.medicore.entity.AppointmentStatus;
import com.medicore.entity.Doctor;
import com.medicore.entity.Gender;
import com.medicore.entity.Patient;
import com.medicore.entity.Role;
import com.medicore.entity.RoleName;
import com.medicore.entity.UserAccount;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumSet;

/**
 * Realistic but synthetic test data shared by the unit tests.
 * "Now" in every unit test is Thursday 12 November 2026, 10:00 London time.
 */
public final class TestData {

    public static final ZoneId LONDON = ZoneId.of("Europe/London");
    public static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-11-12T10:00:00Z"), LONDON);
    public static final LocalDate TODAY = LocalDate.of(2026, 11, 12);       // Thursday
    public static final LocalDate TOMORROW = TODAY.plusDays(1);              // Friday
    public static final LocalDate SATURDAY = LocalDate.of(2026, 11, 14);

    private TestData() {
    }

    public static UserAccount user(long id, String email, RoleName role) {
        UserAccount user = new UserAccount(email, "$2a$10$hash", "Test User " + id);
        user.setId(id);
        user.addRole(new Role(role));
        return user;
    }

    public static Patient patient(long id) {
        Patient patient = new Patient();
        patient.setId(id);
        patient.setFirstName("Olivia");
        patient.setLastName("Bennett");
        patient.setDateOfBirth(LocalDate.of(1990, 4, 12));
        patient.setGender(Gender.FEMALE);
        patient.setEmail("olivia.bennett@example.com");
        patient.setPhone("07700 900001");
        return patient;
    }

    /** Works Monday–Friday, 09:00–17:00, 30-minute consultations. */
    public static Doctor doctor(long id) {
        Doctor doctor = new Doctor();
        doctor.setId(id);
        doctor.setFirstName("Anika");
        doctor.setLastName("Patel");
        doctor.setEmail("dr.patel@medicore.example");
        doctor.setSpecialisation("General Practice");
        doctor.setGmcNumber("7000001");
        doctor.setWorkingDays(EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY));
        doctor.setAvailableFrom(LocalTime.of(9, 0));
        doctor.setAvailableTo(LocalTime.of(17, 0));
        doctor.setConsultationMinutes(30);
        return doctor;
    }

    public static Appointment appointment(long id, Patient patient, Doctor doctor, LocalDate date, LocalTime start,
                                          AppointmentStatus status) {
        Appointment appointment = new Appointment();
        appointment.setId(id);
        appointment.setPatient(patient);
        appointment.setDoctor(doctor);
        appointment.setAppointmentDate(date);
        appointment.setStartTime(start);
        appointment.setEndTime(start.plusMinutes(30));
        appointment.setStatus(status);
        appointment.setReason("Annual health check");
        return appointment;
    }

    public static PatientResponse patientResponse(long id) {
        return new PatientResponse(id, String.format("MCP-%06d", id), "Olivia", "Bennett", "Olivia Bennett",
                LocalDate.of(1990, 4, 12), 36, Gender.FEMALE, "olivia.bennett@example.com", "07700 900001",
                "12 Example Road", "London", "E1 6AN", "Mark Bennett", "07700 900101", false,
                Instant.parse("2026-11-01T09:00:00Z"), Instant.parse("2026-11-01T09:00:00Z"));
    }
}
