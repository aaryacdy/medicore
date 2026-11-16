package com.medicore.service;

import com.medicore.dto.appointment.AppointmentRequest;
import com.medicore.dto.appointment.AppointmentResponse;
import com.medicore.dto.appointment.StatusUpdateRequest;
import com.medicore.dto.common.PageResponse;
import com.medicore.entity.Appointment;
import com.medicore.entity.AppointmentStatus;
import com.medicore.entity.Doctor;
import com.medicore.entity.Patient;
import com.medicore.entity.RoleName;
import com.medicore.exception.BusinessRuleException;
import com.medicore.exception.ConflictException;
import com.medicore.exception.ResourceNotFoundException;
import com.medicore.mapper.AppointmentMapper;
import com.medicore.repository.AppointmentRepository;
import com.medicore.repository.AppointmentSpecifications;
import com.medicore.repository.DoctorRepository;
import com.medicore.repository.PatientRepository;
import com.medicore.repository.UserAccountRepository;
import com.medicore.security.CurrentUser;
import com.medicore.security.CurrentUserService;
import com.medicore.util.PaginationUtils;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Appointment booking and lifecycle.
 *
 * <h2>Double-booking protection (two layers)</h2>
 * <ol>
 *   <li><b>Application check</b> – {@code existsDoctorOverlap(...)} gives a friendly 409 message
 *       in the normal case.</li>
 *   <li><b>Database constraint</b> – two requests can pass step 1 at the same instant. The
 *       PostgreSQL EXCLUDE constraint then rejects the second INSERT; we translate that
 *       {@link DataIntegrityViolationException} into the same 409. This is what makes the
 *       protection safe under concurrency without locking whole tables.</li>
 * </ol>
 */
@Service
public class AppointmentService {

    private static final Set<String> SORT_FIELDS = Set.of("appointmentDate", "startTime", "status", "createdAt");
    private static final Sort DEFAULT_SORT = Sort.by("appointmentDate").descending().and(Sort.by("startTime"));
    /** Passed as excludeId when creating, because no real appointment has a negative id. */
    private static final long NO_APPOINTMENT = -1L;

    private final AppointmentRepository appointmentRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final UserAccountRepository userRepository;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;
    private final Clock clock;

    public AppointmentService(AppointmentRepository appointmentRepository, PatientRepository patientRepository,
                              DoctorRepository doctorRepository, UserAccountRepository userRepository,
                              CurrentUserService currentUserService, AuditService auditService, Clock clock) {
        this.appointmentRepository = appointmentRepository;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.userRepository = userRepository;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ queries

    /**
     * Lists appointments with optional filters. Results are automatically restricted:
     * a DOCTOR only sees their own appointments and a PATIENT only their own.
     */
    @Transactional(readOnly = true)
    public PageResponse<AppointmentResponse> search(LocalDate from, LocalDate to, AppointmentStatus status,
                                                    Long doctorId, Long patientId,
                                                    int page, int size, String sort) {
        CurrentUser currentUser = currentUserService.requireCurrentUser();
        if (currentUser.hasRole(RoleName.DOCTOR) && !currentUser.isStaffWithFullAccess()) {
            doctorId = ownDoctorId(currentUser);
        }
        if (currentUser.hasRole(RoleName.PATIENT) && !currentUser.isStaffWithFullAccess()
                && !currentUser.hasRole(RoleName.DOCTOR)) {
            patientId = ownPatientId(currentUser);
        }

        List<Specification<Appointment>> conditions = new ArrayList<>();
        conditions.add(AppointmentSpecifications.any());
        if (from != null) {
            conditions.add(AppointmentSpecifications.onOrAfter(from));
        }
        if (to != null) {
            conditions.add(AppointmentSpecifications.onOrBefore(to));
        }
        if (status != null) {
            conditions.add(AppointmentSpecifications.hasStatus(status));
        }
        if (doctorId != null) {
            conditions.add(AppointmentSpecifications.forDoctor(doctorId));
        }
        if (patientId != null) {
            conditions.add(AppointmentSpecifications.forPatient(patientId));
        }
        var pageable = PaginationUtils.toPageable(page, size, sort, SORT_FIELDS, DEFAULT_SORT);
        return PageResponse.from(appointmentRepository.findAll(Specification.allOf(conditions), pageable),
                AppointmentMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public AppointmentResponse findById(Long id) {
        Appointment appointment = getWithDetails(id);
        assertCanAccess(appointment, currentUserService.requireCurrentUser());
        return AppointmentMapper.toResponse(appointment);
    }

    // ------------------------------------------------------------------ commands

    @Transactional
    public AppointmentResponse create(AppointmentRequest request) {
        Patient patient = activePatient(request.patientId());
        Doctor doctor = activeDoctor(request.doctorId());
        LocalTime endTime = request.startTime().plusMinutes(doctor.getConsultationMinutes());

        validateBookingRules(doctor, request.appointmentDate(), request.startTime(), endTime);
        assertNoOverlap(doctor, patient, request.appointmentDate(), request.startTime(), endTime, NO_APPOINTMENT);

        Appointment appointment = new Appointment();
        appointment.setPatient(patient);
        appointment.setDoctor(doctor);
        appointment.setAppointmentDate(request.appointmentDate());
        appointment.setStartTime(request.startTime());
        appointment.setEndTime(endTime);
        appointment.setReason(request.reason().trim());
        appointment.setNotes(request.notes());
        appointment.setStatus(AppointmentStatus.SCHEDULED);
        // getReferenceById returns a lazy proxy – no extra SELECT just to set a foreign key
        appointment.setCreatedBy(userRepository.getReferenceById(currentUserService.requireCurrentUser().id()));

        Appointment saved = saveCatchingConcurrentBooking(appointment, doctor);
        auditService.record("CREATE", "APPOINTMENT", saved.getId(), "Appointment booked");
        return AppointmentMapper.toResponse(saved);
    }

    /** Reschedule or edit a SCHEDULED appointment. Completed/cancelled ones are read-only. */
    @Transactional
    public AppointmentResponse update(Long id, AppointmentRequest request) {
        Appointment appointment = getWithDetails(id);
        if (!appointment.isScheduled()) {
            throw new BusinessRuleException("Only scheduled appointments can be changed");
        }
        Patient patient = activePatient(request.patientId());
        Doctor doctor = activeDoctor(request.doctorId());
        LocalTime endTime = request.startTime().plusMinutes(doctor.getConsultationMinutes());

        validateBookingRules(doctor, request.appointmentDate(), request.startTime(), endTime);
        assertNoOverlap(doctor, patient, request.appointmentDate(), request.startTime(), endTime, id);

        appointment.setPatient(patient);
        appointment.setDoctor(doctor);
        appointment.setAppointmentDate(request.appointmentDate());
        appointment.setStartTime(request.startTime());
        appointment.setEndTime(endTime);
        appointment.setReason(request.reason().trim());
        appointment.setNotes(request.notes());

        Appointment saved = saveCatchingConcurrentBooking(appointment, doctor);
        auditService.record("UPDATE", "APPOINTMENT", id, "Appointment updated");
        return AppointmentMapper.toResponse(saved);
    }

    /**
     * Allowed transitions: SCHEDULED → COMPLETED and SCHEDULED → CANCELLED.
     * <ul>
     *   <li>COMPLETED: admin, receptionist, or the appointment's own doctor; not before the start time.</li>
     *   <li>CANCELLED: admin, receptionist, the own doctor, or the own patient (future appointments only).</li>
     * </ul>
     */
    @Transactional
    public AppointmentResponse updateStatus(Long id, StatusUpdateRequest request) {
        Appointment appointment = getWithDetails(id);
        CurrentUser currentUser = currentUserService.requireCurrentUser();
        assertCanAccess(appointment, currentUser);

        if (!appointment.isScheduled()) {
            throw new BusinessRuleException("Appointment is already " + appointment.getStatus()
                    + " and can no longer change status");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        switch (request.status()) {
            case SCHEDULED -> throw new BusinessRuleException("Appointment is already SCHEDULED");
            case COMPLETED -> {
                if (isPatientOnly(currentUser)) {
                    throw new AccessDeniedException("Patients cannot complete appointments");
                }
                if (appointment.startDateTime().isAfter(now)) {
                    throw new BusinessRuleException("An appointment cannot be completed before it starts");
                }
                appointment.setStatus(AppointmentStatus.COMPLETED);
            }
            case CANCELLED -> {
                if (isPatientOnly(currentUser) && !appointment.startDateTime().isAfter(now)) {
                    throw new BusinessRuleException("Past appointments cannot be cancelled online. Please contact reception.");
                }
                appointment.setStatus(AppointmentStatus.CANCELLED);
                appointment.setCancellationReason(request.cancellationReason());
            }
        }
        auditService.record("STATUS_" + request.status(), "APPOINTMENT", id, null);
        return AppointmentMapper.toResponse(appointment);
    }

    /** Permanent delete (ADMIN only) – safeguard: only already-cancelled appointments. */
    @Transactional
    public void delete(Long id) {
        Appointment appointment = appointmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", id));
        if (appointment.getStatus() != AppointmentStatus.CANCELLED) {
            throw new BusinessRuleException("Only cancelled appointments can be deleted. Cancel it first.");
        }
        appointmentRepository.delete(appointment);
        auditService.record("DELETE", "APPOINTMENT", id, "Cancelled appointment permanently deleted");
    }

    // ------------------------------------------------------------------ rules

    /** Package-private so the unit tests can call it directly. */
    void validateBookingRules(Doctor doctor, LocalDate date, LocalTime start, LocalTime end) {
        if (!LocalDateTime.of(date, start).isAfter(LocalDateTime.now(clock))) {
            throw new BusinessRuleException("Appointments must be booked in the future");
        }
        if (!doctor.worksOn(date.getDayOfWeek())) {
            throw new BusinessRuleException(doctor.getFullName() + " does not work on " + date.getDayOfWeek());
        }
        if (start.isBefore(doctor.getAvailableFrom()) || end.isAfter(doctor.getAvailableTo())
                || !end.isAfter(start)) {
            throw new BusinessRuleException(doctor.getFullName() + " is available between "
                    + doctor.getAvailableFrom() + " and " + doctor.getAvailableTo());
        }
        long minutesFromOpening = Duration.between(doctor.getAvailableFrom(), start).toMinutes();
        if (minutesFromOpening % doctor.getConsultationMinutes() != 0) {
            throw new BusinessRuleException("Start time must match one of the doctor's "
                    + doctor.getConsultationMinutes() + "-minute slots");
        }
    }

    private void assertNoOverlap(Doctor doctor, Patient patient, LocalDate date, LocalTime start, LocalTime end,
                                 long excludeId) {
        if (appointmentRepository.existsDoctorOverlap(doctor.getId(), date, start, end, excludeId,
                AppointmentStatus.CANCELLED)) {
            throw new ConflictException(doctor.getFullName() + " already has an appointment at that time");
        }
        if (appointmentRepository.existsPatientOverlap(patient.getId(), date, start, end, excludeId,
                AppointmentStatus.CANCELLED)) {
            throw new ConflictException(patient.getFullName() + " already has another appointment at that time");
        }
    }

    /** saveAndFlush forces the INSERT/UPDATE now, so a constraint violation surfaces here. */
    private Appointment saveCatchingConcurrentBooking(Appointment appointment, Doctor doctor) {
        try {
            return appointmentRepository.saveAndFlush(appointment);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException(doctor.getFullName()
                    + " was just booked for that time by someone else. Please choose another slot.");
        }
    }

    private void assertCanAccess(Appointment appointment, CurrentUser currentUser) {
        if (currentUser.isStaffWithFullAccess()) {
            return;
        }
        if (currentUser.hasRole(RoleName.DOCTOR)
                && appointment.getDoctor().getUser() != null
                && appointment.getDoctor().getUser().getId().equals(currentUser.id())) {
            return;
        }
        if (currentUser.hasRole(RoleName.PATIENT)
                && appointment.getPatient().getUser() != null
                && appointment.getPatient().getUser().getId().equals(currentUser.id())) {
            return;
        }
        throw new AccessDeniedException("Not your appointment");
    }

    private static boolean isPatientOnly(CurrentUser user) {
        return user.hasRole(RoleName.PATIENT) && !user.isStaffWithFullAccess() && !user.hasRole(RoleName.DOCTOR);
    }

    private Long ownDoctorId(CurrentUser user) {
        return doctorRepository.findByUserIdAndDeletedAtIsNull(user.id()).map(Doctor::getId)
                .orElseThrow(() -> new AccessDeniedException("Your account is not linked to a doctor profile"));
    }

    private Long ownPatientId(CurrentUser user) {
        return patientRepository.findByUserIdAndDeletedAtIsNull(user.id()).map(Patient::getId)
                .orElseThrow(() -> new AccessDeniedException("Your account is not linked to a patient record"));
    }

    private Appointment getWithDetails(Long id) {
        return appointmentRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", id));
    }

    private Patient activePatient(Long id) {
        return patientRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Patient", id));
    }

    private Doctor activeDoctor(Long id) {
        return doctorRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor", id));
    }
}
