package com.medicore.service;

import com.medicore.dto.appointment.AppointmentResponse;
import com.medicore.dto.common.PageResponse;
import com.medicore.dto.patient.PatientRequest;
import com.medicore.dto.patient.PatientResponse;
import com.medicore.entity.AppointmentStatus;
import com.medicore.entity.Gender;
import com.medicore.entity.Patient;
import com.medicore.exception.BusinessRuleException;
import com.medicore.exception.ConflictException;
import com.medicore.exception.ResourceNotFoundException;
import com.medicore.mapper.AppointmentMapper;
import com.medicore.mapper.PatientMapper;
import com.medicore.repository.AppointmentRepository;
import com.medicore.repository.AppointmentSpecifications;
import com.medicore.repository.PatientRepository;
import com.medicore.repository.PatientSpecifications;
import com.medicore.security.CurrentUserService;
import com.medicore.util.PaginationUtils;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Business logic for patient records. Role checks live in the controller (@PreAuthorize). */
@Service
public class PatientService {

    private static final Set<String> SORT_FIELDS = Set.of("lastName", "firstName", "dateOfBirth", "createdAt");
    private static final Set<String> HISTORY_SORT_FIELDS = Set.of("appointmentDate", "createdAt");

    private final PatientRepository patientRepository;
    private final AppointmentRepository appointmentRepository;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;
    private final Clock clock;

    public PatientService(PatientRepository patientRepository, AppointmentRepository appointmentRepository,
                          CurrentUserService currentUserService, AuditService auditService, Clock clock) {
        this.patientRepository = patientRepository;
        this.appointmentRepository = appointmentRepository;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<PatientResponse> search(String query, Gender gender, int page, int size, String sort) {
        List<Specification<Patient>> conditions = new ArrayList<>();
        conditions.add(PatientSpecifications.notDeleted());
        if (query != null && !query.isBlank()) {
            conditions.add(PatientSpecifications.matchesText(query));
        }
        if (gender != null) {
            conditions.add(PatientSpecifications.hasGender(gender));
        }
        var pageable = PaginationUtils.toPageable(page, size, sort, SORT_FIELDS,
                Sort.by("lastName").and(Sort.by("firstName")));
        LocalDate today = LocalDate.now(clock);
        return PageResponse.from(patientRepository.findAll(Specification.allOf(conditions), pageable),
                patient -> PatientMapper.toResponse(patient, today));
    }

    @Transactional(readOnly = true)
    public PatientResponse findById(Long id) {
        return PatientMapper.toResponse(getActivePatient(id), LocalDate.now(clock));
    }

    /** The patient record linked to the logged-in PATIENT account. */
    @Transactional(readOnly = true)
    public PatientResponse findMine() {
        Long userId = currentUserService.requireCurrentUser().id();
        Patient patient = patientRepository.findByUserIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ResourceNotFoundException("No patient record is linked to your account"));
        return PatientMapper.toResponse(patient, LocalDate.now(clock));
    }

    @Transactional
    public PatientResponse create(PatientRequest request) {
        if (request.email() != null && !request.email().isBlank()
                && patientRepository.existsByEmailIgnoreCaseAndDeletedAtIsNull(request.email().trim())) {
            throw new ConflictException("A patient with this email already exists");
        }
        Patient saved = patientRepository.save(PatientMapper.toNewEntity(request));
        auditService.record("CREATE", "PATIENT", saved.getId(), "Patient registered");
        return PatientMapper.toResponse(saved, LocalDate.now(clock));
    }

    @Transactional
    public PatientResponse update(Long id, PatientRequest request) {
        Patient patient = getActivePatient(id);
        if (request.email() != null && !request.email().isBlank()
                && patientRepository.existsByEmailIgnoreCaseAndDeletedAtIsNullAndIdNot(request.email().trim(), id)) {
            throw new ConflictException("Another patient already uses this email");
        }
        PatientMapper.applyRequest(patient, request);
        auditService.record("UPDATE", "PATIENT", id, "Patient details updated");
        // No explicit save(): the entity is "managed", so JPA writes the changes on commit (dirty checking).
        return PatientMapper.toResponse(patient, LocalDate.now(clock));
    }

    /**
     * Soft delete with a safeguard: a patient with upcoming scheduled appointments cannot be
     * deleted – staff must cancel those first. History is preserved for past appointments.
     */
    @Transactional
    public void delete(Long id) {
        Patient patient = getActivePatient(id);
        boolean hasUpcoming = appointmentRepository.existsByPatientIdAndStatusAndAppointmentDateGreaterThanEqual(
                id, AppointmentStatus.SCHEDULED, LocalDate.now(clock));
        if (hasUpcoming) {
            throw new BusinessRuleException(
                    "This patient has upcoming scheduled appointments. Cancel them before deleting the patient.");
        }
        patient.setDeletedAt(clock.instant());
        auditService.record("DELETE", "PATIENT", id, "Patient soft-deleted");
    }

    /** Appointment history for one patient, newest first by default. */
    @Transactional(readOnly = true)
    public PageResponse<AppointmentResponse> history(Long id, int page, int size, String sort) {
        getActivePatient(id);
        var pageable = PaginationUtils.toPageable(page, size, sort, HISTORY_SORT_FIELDS,
                Sort.by("appointmentDate").descending().and(Sort.by("startTime").descending()));
        return PageResponse.from(
                appointmentRepository.findAll(AppointmentSpecifications.forPatient(id), pageable),
                AppointmentMapper::toResponse);
    }

    Patient getActivePatient(Long id) {
        return patientRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Patient", id));
    }
}
