package com.medicore.repository;

import com.medicore.entity.Patient;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/**
 * JpaSpecificationExecutor adds findAll(Specification, Pageable), which we use for
 * search + filter + pagination (see {@link PatientSpecifications}).
 */
public interface PatientRepository extends JpaRepository<Patient, Long>, JpaSpecificationExecutor<Patient> {

    Optional<Patient> findByIdAndDeletedAtIsNull(Long id);

    Optional<Patient> findByUserIdAndDeletedAtIsNull(Long userId);

    boolean existsByEmailIgnoreCaseAndDeletedAtIsNull(String email);

    boolean existsByEmailIgnoreCaseAndDeletedAtIsNullAndIdNot(String email, Long id);

    long countByDeletedAtIsNull();
}
