package com.medicore.repository;

import com.medicore.entity.Doctor;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface DoctorRepository extends JpaRepository<Doctor, Long>, JpaSpecificationExecutor<Doctor> {

    Optional<Doctor> findByIdAndDeletedAtIsNull(Long id);

    Optional<Doctor> findByUserIdAndDeletedAtIsNull(Long userId);

    boolean existsByGmcNumber(String gmcNumber);

    boolean existsByGmcNumberAndIdNot(String gmcNumber, Long id);

    boolean existsByEmailIgnoreCaseAndDeletedAtIsNull(String email);

    boolean existsByEmailIgnoreCaseAndDeletedAtIsNullAndIdNot(String email, Long id);

    long countByDeletedAtIsNull();

    @Query("select distinct d.specialisation from Doctor d where d.deletedAt is null order by d.specialisation")
    List<String> findDistinctSpecialisations();
}
