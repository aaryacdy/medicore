package com.medicore.service;

import static com.medicore.support.TestData.FIXED_CLOCK;
import static com.medicore.support.TestData.SATURDAY;
import static com.medicore.support.TestData.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medicore.dto.doctor.AvailabilityRequest;
import com.medicore.dto.doctor.DoctorRequest;
import com.medicore.dto.doctor.TimeSlotResponse;
import com.medicore.entity.AppointmentStatus;
import com.medicore.entity.Doctor;
import com.medicore.entity.RoleName;
import com.medicore.exception.BusinessRuleException;
import com.medicore.repository.AppointmentRepository;
import com.medicore.repository.DoctorRepository;
import com.medicore.security.CurrentUser;
import com.medicore.security.CurrentUserService;
import com.medicore.support.TestData;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class DoctorServiceTest {

    @Mock private DoctorRepository doctorRepository;
    @Mock private AppointmentRepository appointmentRepository;
    @Mock private CurrentUserService currentUserService;
    @Mock private AuditService auditService;

    private DoctorService service;
    private Doctor doctor;

    @BeforeEach
    void setUp() {
        service = new DoctorService(doctorRepository, appointmentRepository, currentUserService, auditService,
                FIXED_CLOCK);
        doctor = TestData.doctor(10);
        doctor.setAvailableFrom(LocalTime.of(9, 0));
        doctor.setAvailableTo(LocalTime.of(12, 0)); // 6 slots: 09:00 … 11:30
    }

    @Test
    @DisplayName("available slots today exclude past slots (≤ 10:00 now) and booked slots (11:00)")
    void availableSlotsExcludePastAndBooked() {
        when(doctorRepository.findByIdAndDeletedAtIsNull(10L)).thenReturn(Optional.of(doctor));
        var booked = TestData.appointment(1, TestData.patient(1), doctor, TODAY, LocalTime.of(11, 0),
                AppointmentStatus.SCHEDULED);
        when(appointmentRepository.findByDoctorIdAndAppointmentDateAndStatusNot(10L, TODAY,
                AppointmentStatus.CANCELLED)).thenReturn(List.of(booked));

        List<TimeSlotResponse> slots = service.availableSlots(10L, TODAY);

        assertThat(slots).extracting(TimeSlotResponse::startTime)
                .containsExactly(LocalTime.of(10, 30), LocalTime.of(11, 30));
    }

    @Test
    @DisplayName("no slots on a day the doctor does not work")
    void noSlotsOnNonWorkingDay() {
        when(doctorRepository.findByIdAndDeletedAtIsNull(10L)).thenReturn(Optional.of(doctor));

        assertThat(service.availableSlots(10L, SATURDAY)).isEmpty();
    }

    @Test
    @DisplayName("create: availableFrom after availableTo → BusinessRuleException")
    void createRejectsInvertedHours() {
        DoctorRequest request = new DoctorRequest("Sophie", "Williams", "dr.williams@medicore.example", null,
                "Paediatrics", "7000003", EnumSet.of(DayOfWeek.MONDAY), LocalTime.of(17, 0), LocalTime.of(9, 0), 20);

        assertThatThrownBy(() -> service.create(request)).isInstanceOf(BusinessRuleException.class);
        verify(doctorRepository, never()).save(any());
    }

    @Test
    @DisplayName("a doctor cannot change ANOTHER doctor's availability")
    void doctorCannotEditOtherDoctorsAvailability() {
        doctor.setUser(TestData.user(30, "dr.patel@medicore.example", RoleName.DOCTOR));
        when(doctorRepository.findByIdAndDeletedAtIsNull(10L)).thenReturn(Optional.of(doctor));
        when(currentUserService.requireCurrentUser())
                .thenReturn(new CurrentUser(31L, "dr.okafor@medicore.example", Set.of(RoleName.DOCTOR)));

        AvailabilityRequest request = new AvailabilityRequest(EnumSet.of(DayOfWeek.MONDAY),
                LocalTime.of(9, 0), LocalTime.of(13, 0), 30);

        assertThatThrownBy(() -> service.updateAvailability(10L, request))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("a doctor CAN change their own availability")
    void doctorCanEditOwnAvailability() {
        doctor.setUser(TestData.user(30, "dr.patel@medicore.example", RoleName.DOCTOR));
        when(doctorRepository.findByIdAndDeletedAtIsNull(10L)).thenReturn(Optional.of(doctor));
        when(currentUserService.requireCurrentUser())
                .thenReturn(new CurrentUser(30L, "dr.patel@medicore.example", Set.of(RoleName.DOCTOR)));

        var response = service.updateAvailability(10L, new AvailabilityRequest(
                EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), LocalTime.of(8, 0), LocalTime.of(13, 0), 20));

        assertThat(response.workingDays()).containsExactly(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY);
        assertThat(response.consultationMinutes()).isEqualTo(20);
    }
}
