package com.medicore.repository;

import com.medicore.entity.Appointment;
import com.medicore.entity.AppointmentStatus;
import java.time.LocalDate;
import org.springframework.data.jpa.domain.Specification;

public final class AppointmentSpecifications {

    private AppointmentSpecifications() {
    }

    public static Specification<Appointment> forDoctor(Long doctorId) {
        return (root, query, cb) -> cb.equal(root.get("doctor").get("id"), doctorId);
    }

    public static Specification<Appointment> forPatient(Long patientId) {
        return (root, query, cb) -> cb.equal(root.get("patient").get("id"), patientId);
    }

    public static Specification<Appointment> hasStatus(AppointmentStatus status) {
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<Appointment> onOrAfter(LocalDate from) {
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("appointmentDate"), from);
    }

    public static Specification<Appointment> onOrBefore(LocalDate to) {
        return (root, query, cb) -> cb.lessThanOrEqualTo(root.get("appointmentDate"), to);
    }

    /** Always-true condition so a list of specifications is never empty. */
    public static Specification<Appointment> any() {
        return (root, query, cb) -> cb.conjunction();
    }
}
