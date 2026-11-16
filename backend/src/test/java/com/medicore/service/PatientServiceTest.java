package com.medicore.service;

import static com.medicore.support.TestData.FIXED_CLOCK;
import static com.medicore.support.TestData.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medicore.dto.patient.PatientRequest;
import com.medicore.dto.patient.PatientResponse;
import com.medicore.entity.AppointmentStatus;
import com.medicore.entity.Gender;
import com.medicore.entity.Patient;
import com.medicore.exception.BusinessRuleException;
import com.medicore.exception.ConflictException;
import com.medicore.exception.ResourceNotFoundException;
import com.medicore.repository.AppointmentRepository;
import com.medicore.repository.PatientRepository;
import com.medicore.security.CurrentUserService;
import com.medicore.support.TestData;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PatientServiceTest {

    @Mock private PatientRepository patientRepository;
    @Mock private AppointmentRepository appointmentRepository;
    @Mock private CurrentUserService currentUserService;
    @Mock private AuditService auditService;

    private PatientService service;

    @BeforeEach
    void setUp() {
        service = new PatientService(patientRepository, appointmentRepository, currentUserService, auditService,
                FIXED_CLOCK);
    }

    private static PatientRequest validRequest(String email) {
        return new PatientRequest("Mohammed", "Hussain", LocalDate.of(1978, 9, 30), Gender.MALE, email,
                "07700 900002", "5 Sample Street", "London", "e15 2gw", "Aisha Hussain", "07700 900102");
    }

    @Test
    @DisplayName("create: saves the patient, upper-cases the postcode, returns a patient number and records an audit entry")
    void createSavesPatient() {
        when(patientRepository.existsByEmailIgnoreCaseAndDeletedAtIsNull("m.hussain@example.com")).thenReturn(false);
        when(patientRepository.save(any(Patient.class))).thenAnswer(invocation -> {
            Patient saved = invocation.getArgument(0);
            saved.setId(42L);
            return saved;
        });

        PatientResponse response = service.create(validRequest("m.hussain@example.com"));

        assertThat(response.patientNumber()).isEqualTo("MCP-000042");
        assertThat(response.postcode()).isEqualTo("E15 2GW");
        assertThat(response.age()).isEqualTo(48); // born 30 Sep 1978, "today" is 12 Nov 2026
        verify(auditService).record(eq("CREATE"), eq("PATIENT"), eq(42L), any());
    }

    @Test
    @DisplayName("create: duplicate email among active patients → ConflictException")
    void createRejectsDuplicateEmail() {
        when(patientRepository.existsByEmailIgnoreCaseAndDeletedAtIsNull("m.hussain@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.create(validRequest("m.hussain@example.com")))
                .isInstanceOf(ConflictException.class);
        verify(patientRepository, never()).save(any());
    }

    @Test
    @DisplayName("update: email already used by ANOTHER patient → ConflictException")
    void updateRejectsEmailOfAnotherPatient() {
        when(patientRepository.findByIdAndDeletedAtIsNull(1L)).thenReturn(Optional.of(TestData.patient(1)));
        when(patientRepository.existsByEmailIgnoreCaseAndDeletedAtIsNullAndIdNot("m.hussain@example.com", 1L))
                .thenReturn(true);

        assertThatThrownBy(() -> service.update(1L, validRequest("m.hussain@example.com")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    @DisplayName("findById: unknown or soft-deleted id → ResourceNotFoundException (404)")
    void findByIdMissing() {
        when(patientRepository.findByIdAndDeletedAtIsNull(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    @DisplayName("delete: safeguard blocks deletion while upcoming scheduled appointments exist")
    void deleteBlockedByUpcomingAppointments() {
        Patient patient = TestData.patient(1);
        when(patientRepository.findByIdAndDeletedAtIsNull(1L)).thenReturn(Optional.of(patient));
        when(appointmentRepository.existsByPatientIdAndStatusAndAppointmentDateGreaterThanEqual(
                1L, AppointmentStatus.SCHEDULED, TODAY)).thenReturn(true);

        assertThatThrownBy(() -> service.delete(1L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("upcoming");
        assertThat(patient.isDeleted()).isFalse();
    }

    @Test
    @DisplayName("delete: soft delete sets deletedAt instead of removing the row")
    void deleteIsSoft() {
        Patient patient = TestData.patient(1);
        when(patientRepository.findByIdAndDeletedAtIsNull(1L)).thenReturn(Optional.of(patient));
        when(appointmentRepository.existsByPatientIdAndStatusAndAppointmentDateGreaterThanEqual(
                1L, AppointmentStatus.SCHEDULED, TODAY)).thenReturn(false);

        service.delete(1L);

        assertThat(patient.getDeletedAt()).isEqualTo(FIXED_CLOCK.instant());
        verify(patientRepository, never()).delete(any());
    }
}
