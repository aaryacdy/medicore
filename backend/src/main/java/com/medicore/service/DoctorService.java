package com.medicore.service;

import com.medicore.dto.common.PageResponse;
import com.medicore.dto.doctor.AvailabilityRequest;
import com.medicore.dto.doctor.DoctorRequest;
import com.medicore.dto.doctor.DoctorResponse;
import com.medicore.dto.doctor.TimeSlotResponse;
import com.medicore.entity.Appointment;
import com.medicore.entity.AppointmentStatus;
import com.medicore.entity.Doctor;
import com.medicore.entity.RoleName;
import com.medicore.exception.BusinessRuleException;
import com.medicore.exception.ConflictException;
import com.medicore.exception.ResourceNotFoundException;
import com.medicore.mapper.DoctorMapper;
import com.medicore.repository.AppointmentRepository;
import com.medicore.repository.DoctorRepository;
import com.medicore.repository.DoctorSpecifications;
import com.medicore.security.CurrentUser;
import com.medicore.security.CurrentUserService;
import com.medicore.util.PaginationUtils;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DoctorService {

    private static final Set<String> SORT_FIELDS = Set.of("lastName", "firstName", "specialisation", "createdAt");

    private final DoctorRepository doctorRepository;
    private final AppointmentRepository appointmentRepository;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;
    private final Clock clock;

    public DoctorService(DoctorRepository doctorRepository, AppointmentRepository appointmentRepository,
                         CurrentUserService currentUserService, AuditService auditService, Clock clock) {
        this.doctorRepository = doctorRepository;
        this.appointmentRepository = appointmentRepository;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<DoctorResponse> search(String query, String specialisation, DayOfWeek availableOn,
                                               int page, int size, String sort) {
        List<Specification<Doctor>> conditions = new ArrayList<>();
        conditions.add(DoctorSpecifications.notDeleted());
        if (query != null && !query.isBlank()) {
            conditions.add(DoctorSpecifications.matchesText(query));
        }
        if (specialisation != null && !specialisation.isBlank()) {
            conditions.add(DoctorSpecifications.hasSpecialisation(specialisation.trim()));
        }
        if (availableOn != null) {
            conditions.add(DoctorSpecifications.worksOn(availableOn));
        }
        var pageable = PaginationUtils.toPageable(page, size, sort, SORT_FIELDS, Sort.by("lastName"));
        return PageResponse.from(doctorRepository.findAll(Specification.allOf(conditions), pageable),
                DoctorMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public DoctorResponse findById(Long id) {
        return DoctorMapper.toResponse(getActiveDoctor(id));
    }

    @Transactional(readOnly = true)
    public List<String> specialisations() {
        return doctorRepository.findDistinctSpecialisations();
    }

    @Transactional
    public DoctorResponse create(DoctorRequest request) {
        validateHours(request.availableFrom(), request.availableTo(), request.consultationMinutes());
        if (doctorRepository.existsByGmcNumber(request.gmcNumber())) {
            throw new ConflictException("A doctor with this GMC number already exists");
        }
        if (doctorRepository.existsByEmailIgnoreCaseAndDeletedAtIsNull(request.email().trim())) {
            throw new ConflictException("A doctor with this email already exists");
        }
        Doctor saved = doctorRepository.save(DoctorMapper.toNewEntity(request));
        auditService.record("CREATE", "DOCTOR", saved.getId(), "Doctor registered");
        return DoctorMapper.toResponse(saved);
    }

    @Transactional
    public DoctorResponse update(Long id, DoctorRequest request) {
        Doctor doctor = getActiveDoctor(id);
        validateHours(request.availableFrom(), request.availableTo(), request.consultationMinutes());
        if (doctorRepository.existsByGmcNumberAndIdNot(request.gmcNumber(), id)) {
            throw new ConflictException("Another doctor already uses this GMC number");
        }
        if (doctorRepository.existsByEmailIgnoreCaseAndDeletedAtIsNullAndIdNot(request.email().trim(), id)) {
            throw new ConflictException("Another doctor already uses this email");
        }
        DoctorMapper.applyRequest(doctor, request);
        auditService.record("UPDATE", "DOCTOR", id, "Doctor profile updated");
        return DoctorMapper.toResponse(doctor);
    }

    /**
     * ADMIN can change anyone's availability; a DOCTOR can only change their own.
     * Existing appointments are not touched – they stay valid even if hours change.
     */
    @Transactional
    public DoctorResponse updateAvailability(Long id, AvailabilityRequest request) {
        Doctor doctor = getActiveDoctor(id);
        CurrentUser currentUser = currentUserService.requireCurrentUser();
        boolean isOwnProfile = doctor.getUser() != null && doctor.getUser().getId().equals(currentUser.id());
        if (!currentUser.hasRole(RoleName.ADMIN) && !isOwnProfile) {
            throw new AccessDeniedException("Doctors can only change their own availability");
        }
        validateHours(request.availableFrom(), request.availableTo(), request.consultationMinutes());
        doctor.setWorkingDays(request.workingDays());
        doctor.setAvailableFrom(request.availableFrom());
        doctor.setAvailableTo(request.availableTo());
        doctor.setConsultationMinutes(request.consultationMinutes());
        auditService.record("UPDATE_AVAILABILITY", "DOCTOR", id, "Availability changed");
        return DoctorMapper.toResponse(doctor);
    }

    @Transactional
    public void delete(Long id) {
        Doctor doctor = getActiveDoctor(id);
        boolean hasUpcoming = appointmentRepository.existsByDoctorIdAndStatusAndAppointmentDateGreaterThanEqual(
                id, AppointmentStatus.SCHEDULED, LocalDate.now(clock));
        if (hasUpcoming) {
            throw new BusinessRuleException(
                    "This doctor has upcoming scheduled appointments. Cancel or reassign them first.");
        }
        doctor.setDeletedAt(clock.instant());
        auditService.record("DELETE", "DOCTOR", id, "Doctor soft-deleted");
    }

    /**
     * Free slots for a doctor on a date: all slots within working hours, minus slots that
     * overlap existing non-cancelled appointments, minus slots already in the past.
     */
    @Transactional(readOnly = true)
    public List<TimeSlotResponse> availableSlots(Long doctorId, LocalDate date) {
        Doctor doctor = getActiveDoctor(doctorId);
        LocalDate today = LocalDate.now(clock);
        if (date.isBefore(today) || !doctor.worksOn(date.getDayOfWeek())) {
            return List.of();
        }
        List<Appointment> booked = appointmentRepository.findByDoctorIdAndAppointmentDateAndStatusNot(
                doctorId, date, AppointmentStatus.CANCELLED);
        LocalTime now = LocalTime.now(clock);

        List<TimeSlotResponse> slots = new ArrayList<>();
        LocalTime slotStart = doctor.getAvailableFrom();
        int minutes = doctor.getConsultationMinutes();
        while (!slotStart.plusMinutes(minutes).isAfter(doctor.getAvailableTo())
                && slotStart.plusMinutes(minutes).isAfter(slotStart)) { // second check guards midnight wrap
            LocalTime slotEnd = slotStart.plusMinutes(minutes);
            final LocalTime start = slotStart;
            boolean overlaps = booked.stream().anyMatch(a ->
                    a.getStartTime().isBefore(slotEnd) && a.getEndTime().isAfter(start));
            boolean inPast = date.equals(today) && !start.isAfter(now);
            if (!overlaps && !inPast) {
                slots.add(new TimeSlotResponse(start, slotEnd));
            }
            slotStart = slotEnd;
        }
        return slots;
    }

    Doctor getActiveDoctor(Long id) {
        return doctorRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor", id));
    }

    private static void validateHours(LocalTime from, LocalTime to, Integer consultationMinutes) {
        if (!from.isBefore(to)) {
            throw new BusinessRuleException("availableFrom must be before availableTo");
        }
        if (from.plusMinutes(consultationMinutes).isAfter(to)) {
            throw new BusinessRuleException("Working hours must fit at least one consultation");
        }
    }
}
