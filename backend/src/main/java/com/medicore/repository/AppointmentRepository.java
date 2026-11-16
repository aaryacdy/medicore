package com.medicore.repository;

import com.medicore.entity.Appointment;
import com.medicore.entity.AppointmentStatus;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppointmentRepository extends JpaRepository<Appointment, Long>, JpaSpecificationExecutor<Appointment> {

    /**
     * Overridden only to add an entity graph: patient and doctor are fetched in the same
     * SQL query (a join) instead of one extra query per row – the classic "N+1" fix.
     */
    @Override
    @EntityGraph(attributePaths = {"patient", "doctor"})
    Page<Appointment> findAll(Specification<Appointment> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"patient", "doctor"})
    Optional<Appointment> findWithDetailsById(Long id);

    /**
     * True if the doctor already has a non-cancelled appointment overlapping [start, end).
     * Two ranges overlap when existing.start < new.end AND existing.end > new.start.
     * Pass excludeId = -1 when creating; pass the appointment's own id when updating.
     */
    @Query("""
            select count(a) > 0 from Appointment a
            where a.doctor.id = :doctorId
              and a.appointmentDate = :date
              and a.status <> :cancelled
              and a.startTime < :endTime
              and a.endTime > :startTime
              and a.id <> :excludeId
            """)
    boolean existsDoctorOverlap(@Param("doctorId") Long doctorId,
                                @Param("date") LocalDate date,
                                @Param("startTime") LocalTime startTime,
                                @Param("endTime") LocalTime endTime,
                                @Param("excludeId") Long excludeId,
                                @Param("cancelled") AppointmentStatus cancelled);

    /** Same check for the patient – a patient cannot be in two places at once. */
    @Query("""
            select count(a) > 0 from Appointment a
            where a.patient.id = :patientId
              and a.appointmentDate = :date
              and a.status <> :cancelled
              and a.startTime < :endTime
              and a.endTime > :startTime
              and a.id <> :excludeId
            """)
    boolean existsPatientOverlap(@Param("patientId") Long patientId,
                                 @Param("date") LocalDate date,
                                 @Param("startTime") LocalTime startTime,
                                 @Param("endTime") LocalTime endTime,
                                 @Param("excludeId") Long excludeId,
                                 @Param("cancelled") AppointmentStatus cancelled);

    /** Non-cancelled appointments of one doctor on one day – used to compute free slots. */
    List<Appointment> findByDoctorIdAndAppointmentDateAndStatusNot(Long doctorId, LocalDate date,
                                                                   AppointmentStatus status);

    boolean existsByPatientIdAndStatusAndAppointmentDateGreaterThanEqual(Long patientId, AppointmentStatus status,
                                                                         LocalDate date);

    boolean existsByDoctorIdAndStatusAndAppointmentDateGreaterThanEqual(Long doctorId, AppointmentStatus status,
                                                                        LocalDate date);

    long countByAppointmentDate(LocalDate date);

    long countByStatus(AppointmentStatus status);

    @EntityGraph(attributePaths = {"patient", "doctor"})
    List<Appointment> findTop5ByOrderByCreatedAtDesc();

    /** Returns rows of [LocalDate date, Long count] for the dashboard chart. */
    @Query("""
            select a.appointmentDate, count(a) from Appointment a
            where a.appointmentDate between :from and :to
            group by a.appointmentDate
            order by a.appointmentDate
            """)
    List<Object[]> countPerDay(@Param("from") LocalDate from, @Param("to") LocalDate to);
}
