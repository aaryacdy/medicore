package com.medicore.repository;

import com.medicore.entity.Doctor;
import jakarta.persistence.criteria.Join;
import java.time.DayOfWeek;
import org.springframework.data.jpa.domain.Specification;

public final class DoctorSpecifications {

    private DoctorSpecifications() {
    }

    public static Specification<Doctor> notDeleted() {
        return (root, query, cb) -> cb.isNull(root.get("deletedAt"));
    }

    public static Specification<Doctor> matchesText(String text) {
        String pattern = "%" + text.trim().toLowerCase() + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("firstName")), pattern),
                cb.like(cb.lower(root.get("lastName")), pattern),
                cb.like(cb.lower(root.get("email")), pattern),
                cb.like(cb.lower(root.get("specialisation")), pattern),
                cb.like(root.get("gmcNumber"), pattern));
    }

    public static Specification<Doctor> hasSpecialisation(String specialisation) {
        return (root, query, cb) -> cb.equal(cb.lower(root.get("specialisation")), specialisation.toLowerCase());
    }

    /** Doctors who work on the given day of the week (joins the doctor_working_days table). */
    public static Specification<Doctor> worksOn(DayOfWeek day) {
        return (root, query, cb) -> {
            Join<Doctor, DayOfWeek> days = root.join("workingDays");
            if (query != null) {
                query.distinct(true);
            }
            return cb.equal(days, day);
        };
    }
}
