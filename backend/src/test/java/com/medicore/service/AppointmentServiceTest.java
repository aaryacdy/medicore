package com.medicore.service;

import static com.medicore.support.TestData.FIXED_CLOCK;
import static com.medicore.support.TestData.SATURDAY;
import static com.medicore.support.TestData.TODAY;
import static com.medicore.support.TestData.TOMORROW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medicore.dto.appointment.AppointmentRequest;
import com.medicore.dto.appointment.AppointmentResponse;
import com.medicore.dto.appointment.StatusUpdateRequest;
import com.medicore.entity.Appointment;
import com.medicore.entity.AppointmentStatus;
import com.medicore.entity.Doctor;
import com.medicore.entity.Patient;
import com.medicore.entity.RoleName;
import com.medicore.exception.BusinessRuleException;
import com.medicore.exception.ConflictException;
import com.medicore.repository.AppointmentRepository;
import com.medicore.repository.DoctorRepository;
import com.medicore.repository.PatientRepository;
import com.medicore.repository.UserAccountRepository;
import com.medicore.security.CurrentUser;
import com.medicore.security.CurrentUserService;
import com.medicore.support.TestData;
import java.time.LocalTime;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;

/**
 * Unit tests for the booking rules. Repositories are Mockito mocks, so these tests
 * run in milliseconds and need no database. "Now" = Thursday 12 Nov 2026 10:00.
 */
@ExtendWith(MockitoExtension.class)
class AppointmentServiceTest {

    @Mock private AppointmentRepository appointmentRepository;
    @Mock private PatientRepository patientRepository;
    @Mock private DoctorRepository doctorRepository;
    @Mock private UserAccountRepository userRepository;
    @Mock private CurrentUserService currentUserService;
    @Mock private AuditService auditService;

    private AppointmentService service;
    private Patient patient;
    private Doctor doctor;

    private static final CurrentUser RECEPTIONIST =
            new CurrentUser(2L, "reception@medicore.example", Set.of(RoleName.RECEPTIONIST));

    @BeforeEach
    void setUp() {
        service = new AppointmentService(appointmentRepository, patientRepository, doctorRepository,
                userRepository, currentUserService, auditService, FIXED_CLOCK);
        patient = TestData.patient(20);
        doctor = TestData.doctor(10);
    }

    private void givenPatientAndDoctorExist() {
        when(patientRepository.findByIdAndDeletedAtIsNull(20L)).thenReturn(Optional.of(patient));
        when(doctorRepository.findByIdAndDeletedAtIsNull(10L)).thenReturn(Optional.of(doctor));
    }

    private static AppointmentRequest request(java.time.LocalDate date, LocalTime start) {
        return new AppointmentRequest(20L, 10L, date, start, "Annual health check", null);
    }

    @Nested
    @DisplayName("booking a new appointment")
    class Create {

        @Test
        @DisplayName("free slot → saved as SCHEDULED with end time = start + consultation length")
        void bookingFreeSlotSucceeds() {
            givenPatientAndDoctorExist();
            when(appointmentRepository.existsDoctorOverlap(anyLong(), any(), any(), any(), anyLong(), any()))
                    .thenReturn(false);
            when(appointmentRepository.existsPatientOverlap(anyLong(), any(), any(), any(), anyLong(), any()))
                    .thenReturn(false);
            when(currentUserService.requireCurrentUser()).thenReturn(RECEPTIONIST);
            when(userRepository.getReferenceById(2L)).thenReturn(TestData.user(2, "reception@medicore.example",
                    RoleName.RECEPTIONIST));
            when(appointmentRepository.saveAndFlush(any(Appointment.class))).thenAnswer(invocation -> {
                Appointment saved = invocation.getArgument(0);
                saved.setId(100L);
                return saved;
            });

            AppointmentResponse response = service.create(request(TOMORROW, LocalTime.of(9, 30)));

            assertThat(response.id()).isEqualTo(100L);
            assertThat(response.status()).isEqualTo(AppointmentStatus.SCHEDULED);
            assertThat(response.endTime()).isEqualTo(LocalTime.of(10, 0));
            assertThat(response.doctorName()).isEqualTo("Dr Anika Patel");
            verify(auditService).record(eq("CREATE"), eq("APPOINTMENT"), eq(100L), any());
        }

        @Test
        @DisplayName("doctor already booked at that time → 409 Conflict and nothing is saved")
        void doubleBookingIsRejected() {
            givenPatientAndDoctorExist();
            when(appointmentRepository.existsDoctorOverlap(eq(10L), eq(TOMORROW), eq(LocalTime.of(9, 30)),
                    eq(LocalTime.of(10, 0)), eq(-1L), eq(AppointmentStatus.CANCELLED))).thenReturn(true);

            assertThatThrownBy(() -> service.create(request(TOMORROW, LocalTime.of(9, 30))))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("already has an appointment");
            verify(appointmentRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("patient already has another appointment at that time → 409 Conflict")
        void patientDoubleBookingIsRejected() {
            givenPatientAndDoctorExist();
            when(appointmentRepository.existsDoctorOverlap(anyLong(), any(), any(), any(), anyLong(), any()))
                    .thenReturn(false);
            when(appointmentRepository.existsPatientOverlap(anyLong(), any(), any(), any(), anyLong(), any()))
                    .thenReturn(true);

            assertThatThrownBy(() -> service.create(request(TOMORROW, LocalTime.of(9, 30))))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("Olivia Bennett");
        }

        @Test
        @DisplayName("concurrent request wins the race → DB exclusion constraint → still 409 Conflict")
        void concurrentBookingCaughtByDatabaseConstraint() {
            givenPatientAndDoctorExist();
            when(appointmentRepository.existsDoctorOverlap(anyLong(), any(), any(), any(), anyLong(), any()))
                    .thenReturn(false);
            when(appointmentRepository.existsPatientOverlap(anyLong(), any(), any(), any(), anyLong(), any()))
                    .thenReturn(false);
            when(currentUserService.requireCurrentUser()).thenReturn(RECEPTIONIST);
            when(appointmentRepository.saveAndFlush(any(Appointment.class)))
                    .thenThrow(new DataIntegrityViolationException("ex_appointments_no_doctor_overlap"));

            assertThatThrownBy(() -> service.create(request(TOMORROW, LocalTime.of(9, 30))))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("just booked");
            verify(auditService, never()).record(any(), any(), any(), any());
        }

        @Test
        @DisplayName("time in the past → 400 Business rule")
        void pastTimeIsRejected() {
            givenPatientAndDoctorExist();
            assertThatThrownBy(() -> service.create(request(TODAY, LocalTime.of(9, 30))))
                    .isInstanceOf(BusinessRuleException.class)
                    .hasMessageContaining("future");
        }

        @Test
        @DisplayName("doctor does not work on Saturdays → 400 Business rule")
        void nonWorkingDayIsRejected() {
            givenPatientAndDoctorExist();
            assertThatThrownBy(() -> service.create(request(SATURDAY, LocalTime.of(9, 30))))
                    .isInstanceOf(BusinessRuleException.class)
                    .hasMessageContaining("SATURDAY");
        }

        @Test
        @DisplayName("08:30 is before the doctor's 09:00 start → 400 Business rule")
        void outsideWorkingHoursIsRejected() {
            givenPatientAndDoctorExist();
            assertThatThrownBy(() -> service.create(request(TOMORROW, LocalTime.of(8, 30))))
                    .isInstanceOf(BusinessRuleException.class)
                    .hasMessageContaining("available between");
        }

        @Test
        @DisplayName("16:45 + 30 min would end after 17:00 → 400 Business rule")
        void endingAfterHoursIsRejected() {
            givenPatientAndDoctorExist();
            assertThatThrownBy(() -> service.create(request(TOMORROW, LocalTime.of(16, 45))))
                    .isInstanceOf(BusinessRuleException.class);
        }

        @Test
        @DisplayName("09:15 does not match a 30-minute slot boundary → 400 Business rule")
        void misalignedSlotIsRejected() {
            givenPatientAndDoctorExist();
            assertThatThrownBy(() -> service.create(request(TOMORROW, LocalTime.of(9, 15))))
                    .isInstanceOf(BusinessRuleException.class)
                    .hasMessageContaining("30-minute slots");
        }
    }

    @Nested
    @DisplayName("changing status")
    class UpdateStatus {

        @Test
        @DisplayName("receptionist cancels a scheduled appointment → CANCELLED with reason")
        void cancelStoresReason() {
            Appointment appointment = TestData.appointment(5, patient, doctor, TOMORROW, LocalTime.of(9, 0),
                    AppointmentStatus.SCHEDULED);
            when(appointmentRepository.findWithDetailsById(5L)).thenReturn(Optional.of(appointment));
            when(currentUserService.requireCurrentUser()).thenReturn(RECEPTIONIST);

            AppointmentResponse response = service.updateStatus(5L,
                    new StatusUpdateRequest(AppointmentStatus.CANCELLED, "Patient unwell"));

            assertThat(response.status()).isEqualTo(AppointmentStatus.CANCELLED);
            assertThat(response.cancellationReason()).isEqualTo("Patient unwell");
            verify(auditService).record(eq("STATUS_CANCELLED"), eq("APPOINTMENT"), eq(5L), isNull());
        }

        @Test
        @DisplayName("a COMPLETED appointment is terminal and cannot be cancelled")
        void terminalStatusCannotChange() {
            Appointment appointment = TestData.appointment(5, patient, doctor, TODAY, LocalTime.of(9, 0),
                    AppointmentStatus.COMPLETED);
            when(appointmentRepository.findWithDetailsById(5L)).thenReturn(Optional.of(appointment));
            when(currentUserService.requireCurrentUser()).thenReturn(RECEPTIONIST);

            assertThatThrownBy(() -> service.updateStatus(5L,
                    new StatusUpdateRequest(AppointmentStatus.CANCELLED, null)))
                    .isInstanceOf(BusinessRuleException.class)
                    .hasMessageContaining("already COMPLETED");
        }

        @Test
        @DisplayName("cannot mark an appointment COMPLETED before it starts")
        void cannotCompleteFutureAppointment() {
            Appointment appointment = TestData.appointment(5, patient, doctor, TOMORROW, LocalTime.of(9, 0),
                    AppointmentStatus.SCHEDULED);
            when(appointmentRepository.findWithDetailsById(5L)).thenReturn(Optional.of(appointment));
            when(currentUserService.requireCurrentUser()).thenReturn(RECEPTIONIST);

            assertThatThrownBy(() -> service.updateStatus(5L,
                    new StatusUpdateRequest(AppointmentStatus.COMPLETED, null)))
                    .isInstanceOf(BusinessRuleException.class)
                    .hasMessageContaining("before it starts");
        }

        @Test
        @DisplayName("a patient cannot touch another patient's appointment → AccessDenied (403)")
        void patientCannotChangeSomeoneElsesAppointment() {
            patient.setUser(TestData.user(50, "owner@example.com", RoleName.PATIENT));
            Appointment appointment = TestData.appointment(5, patient, doctor, TOMORROW, LocalTime.of(9, 0),
                    AppointmentStatus.SCHEDULED);
            when(appointmentRepository.findWithDetailsById(5L)).thenReturn(Optional.of(appointment));
            when(currentUserService.requireCurrentUser())
                    .thenReturn(new CurrentUser(99L, "intruder@example.com", Set.of(RoleName.PATIENT)));

            assertThatThrownBy(() -> service.updateStatus(5L,
                    new StatusUpdateRequest(AppointmentStatus.CANCELLED, null)))
                    .isInstanceOf(AccessDeniedException.class);
        }

        @Test
        @DisplayName("a patient CAN cancel their own future appointment")
        void patientCanCancelOwnFutureAppointment() {
            patient.setUser(TestData.user(50, "olivia.bennett@example.com", RoleName.PATIENT));
            Appointment appointment = TestData.appointment(5, patient, doctor, TOMORROW, LocalTime.of(9, 0),
                    AppointmentStatus.SCHEDULED);
            when(appointmentRepository.findWithDetailsById(5L)).thenReturn(Optional.of(appointment));
            when(currentUserService.requireCurrentUser())
                    .thenReturn(new CurrentUser(50L, "olivia.bennett@example.com", Set.of(RoleName.PATIENT)));

            AppointmentResponse response = service.updateStatus(5L,
                    new StatusUpdateRequest(AppointmentStatus.CANCELLED, "Feeling better"));

            assertThat(response.status()).isEqualTo(AppointmentStatus.CANCELLED);
        }
    }

    @Test
    @DisplayName("delete is refused unless the appointment is already CANCELLED")
    void deleteRequiresCancelledStatus() {
        Appointment appointment = TestData.appointment(5, patient, doctor, TOMORROW, LocalTime.of(9, 0),
                AppointmentStatus.SCHEDULED);
        when(appointmentRepository.findById(5L)).thenReturn(Optional.of(appointment));

        assertThatThrownBy(() -> service.delete(5L)).isInstanceOf(BusinessRuleException.class);
        verify(appointmentRepository, never()).delete(any());
    }
}
