package com.medicore.repository;

import com.medicore.entity.Gender;
import com.medicore.entity.Patient;
import org.springframework.data.jpa.domain.Specification;

/**
 * Small, composable WHERE-clause building blocks for patient search.
 * Each method returns one condition; the service combines the ones it needs.
 */
public final class PatientSpecifications {

    private PatientSpecifications() {
    }

    public static Specification<Patient> notDeleted() {
        return (root, query, cb) -> cb.isNull(root.get("deletedAt"));
    }

    /** Free-text search across name, email and phone (case-insensitive "contains"). */
    public static Specification<Patient> matchesText(String text) {
        String pattern = "%" + text.trim().toLowerCase() + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("firstName")), pattern),
                cb.like(cb.lower(root.get("lastName")), pattern),
                cb.like(cb.lower(cb.concat(cb.concat(root.get("firstName"), " "), root.get("lastName"))), pattern),
                cb.like(cb.lower(root.get("email")), pattern),
                cb.like(root.get("phone"), pattern));
    }

    public static Specification<Patient> hasGender(Gender gender) {
        return (root, query, cb) -> cb.equal(root.get("gender"), gender);
    }
}
